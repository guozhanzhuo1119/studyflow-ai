package com.studyflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.studyflow.ai.AiDtos;
import com.studyflow.ai.StudyAgent;
import com.studyflow.common.ApiException;
import com.studyflow.dto.ArchiveDtos;
import com.studyflow.entity.Discipline;
import com.studyflow.entity.KnowledgePoint;
import com.studyflow.entity.Subject;
import com.studyflow.mapper.DisciplineMapper;
import com.studyflow.mapper.KnowledgePointMapper;
import com.studyflow.mapper.SubjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 首页灵感 Agent 编排（已升级为 AiServices 多轮真 Agent）。
 *
 * 职责：
 * 1. 从库里取真实的知识结构（学科 / 科目 / 知识点），交给 AI 做目标消歧；
 * 2. 组装带护栏的 system instruction，调 StudyAgent 跑多轮推理（工具真执行+回喂）；
 * 3. 校验 AI 返回的 target_id / knowledge_point_id 必须真实存在，杜绝幻觉 id；
 * 4. 校验录题内容逐字来自用户输入（数据来源护栏），否则标 warn；
 * 5. 只返回预览动作，写库仍由用户确认后走既有 CRUD（数据主权在 Java）。
 */
@Service
public class ArchiveService {

    private static final Logger log = LoggerFactory.getLogger(ArchiveService.class);
    private static final int MAX_HISTORY = 12;
    private static final int MAX_STRUCTURE = 80;

    private final StudyAgent studyAgent;
    private final DisciplineMapper disciplineMapper;
    private final SubjectMapper subjectMapper;
    private final KnowledgePointMapper knowledgePointMapper;

    public ArchiveService(StudyAgent studyAgent,
                          DisciplineMapper disciplineMapper,
                          SubjectMapper subjectMapper,
                          KnowledgePointMapper knowledgePointMapper) {
        this.studyAgent = studyAgent;
        this.disciplineMapper = disciplineMapper;
        this.subjectMapper = subjectMapper;
        this.knowledgePointMapper = knowledgePointMapper;
    }

    public ArchiveDtos.ArchiveChatResponse chat(ArchiveDtos.ArchiveChatRequest request) {
        String message = request.message() == null ? "" : request.message().strip();
        if (message.isEmpty()) {
            throw new ApiException(400, "消息不能为空");
        }
        String mode = "loose".equalsIgnoreCase(request.mode()) ? "loose" : "strict";

        // ---- 真实结构（消歧 + 校验）----
        List<Discipline> disciplines = disciplineMapper.selectList(
                new LambdaQueryWrapper<Discipline>().orderByAsc(Discipline::getOrderNum));
        List<Subject> subjects = subjectMapper.selectList(null);
        List<KnowledgePoint> points = knowledgePointMapper.selectList(null);

        Map<String, String> discNameById = new HashMap<>();
        for (Discipline d : disciplines) {
            discNameById.put(d.getId(), d.getName());
        }
        Map<String, String> kpNameById = new HashMap<>();
        for (KnowledgePoint kp : points) {
            kpNameById.put(kp.getId(), kp.getName());
        }

        StringBuilder structureSb = new StringBuilder();
        Set<String> knownIds = new LinkedHashSet<>();
        int shown = 0;
        for (Discipline d : disciplines) {
            structureSb.append("- ").append(d.getId()).append(" | discipline | ")
                    .append(nvl(d.getName())).append(" | ").append(nvl(d.getName())).append('\n');
            knownIds.add(d.getId());
            shown++;
        }
        for (Subject s : subjects) {
            String parent = discNameById.getOrDefault(s.getDisciplineId(), "");
            String path = parent.isEmpty() ? s.getName() : parent + " › " + s.getName();
            structureSb.append("- ").append(s.getId()).append(" | subject | ")
                    .append(nvl(s.getName())).append(" | ").append(path).append('\n');
            knownIds.add(s.getId());
            shown++;
        }
        // 知识点只展示前若干条，避免 prompt 过长；完整匹配交给工具实时查
        for (KnowledgePoint kp : points) {
            if (shown < MAX_STRUCTURE) {
                structureSb.append("- ").append(kp.getId()).append(" | knowledge_point | ")
                        .append(nvl(kp.getName())).append(" | (小节 ").append(nvl(kp.getSectionId())).append(")\n");
                shown++;
            }
            // 所有真实知识点 id 都进校验集合（即使没塞进 prompt）
            knownIds.add(kp.getId());
        }

        String historyHint = historyHint(request.history());
        String instruction = buildInstruction(mode, structureSb.toString(), historyHint);

        AiDtos.StudyReply reply;
        try {
            reply = studyAgent.chat(instruction, message);
        } catch (Exception e) {
            log.error("学习 Agent 模型调用失败", e);
            throw new ApiException(502, "模型调用失败：" + e.getClass().getSimpleName() + ": " + e.getMessage());
        }

        String replyText = reply == null || reply.reply() == null || reply.reply().isBlank()
                ? "好的。" : reply.reply().strip();
        List<ArchiveDtos.ArchiveActionView> views = new ArrayList<>();
        if (reply != null) {
            for (AiDtos.StudyAction action : reply.safeActions()) {
                ArchiveDtos.ArchiveActionView view = toView(action, knownIds, kpNameById, message);
                if (view != null) {
                    views.add(view);
                }
            }
        }

        log.info("学习 Agent 完成：mode={}, actions={}, reply_chars={}",
                mode, views.size(), replyText.length());
        return new ArchiveDtos.ArchiveChatResponse(replyText, views);
    }

    // ------------------------------------------------------------------ prompt

    private String buildInstruction(String mode, String structure, String historyHint) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是「学流智学」的学习 Agent，有两个职责：①灵感归档（记笔记/建学科）；②题目录入（把用户粘贴的题目结构化进题库）。\n\n");

        sb.append("【铁律 · 数据主权】\n")
                .append("1. 你【绝不】真正写入数据。你只输出结构化预览草稿，由前端展示、用户确认后，Java 后端才会写入。\n")
                .append("2. 题目录入时：题干、选项、答案【必须逐字来自用户本轮输入】，禁止改写、禁止生成新题、禁止补充原文没有的内容。")
                .append("这是数据来源红线，违反即为幻觉。\n")
                .append("3. 目标 id 必须是【现有结构】或工具返回的真实 id，禁止编造。\n")
                .append("4. 【重要】用户明确粘贴了题目要录入时，你的首要任务是生成 create_problem 草稿，不要因为找不到知识点就拒绝。")
                .append("知识点匹配不到就把 knowledge_point_id 留空、knowledge_point_name 写用户提到的名称；系统会自动归类到现有知识点，用户之后也能调整。")
                .append("只有在用户既没给题目内容、又无法判断意图时，才用 reply 追问。\n\n");

        sb.append("【可用工具 · 录题时建议调用】\n")
                .append("- findSimilarQuestions(content)：录入题目时，先用题干调用它查重；若发现相似题，在 reply 里提醒用户可能重复。\n")
                .append("- lookupKnowledgePoint(keyword)：录入题目或归档笔记时，用名称关键词调用它查真实知识点 id，填到 knowledge_point_id/target_id。\n")
                .append("工具结果只是辅助：查不到也要照常生成草稿（id 留空即可），不要停在工具这一步。普通闲聊无需调用工具。\n\n");

        sb.append("【动作类型 type】\n")
                .append("- create_problem：用户粘贴了一道题、要求录入题库。填 question_type(single|multiple|judge|blank|short)、")
                .append("title、content(题干原文)、options(JSON数组字符串)、answer、explanation、difficulty(1-5)、knowledge_point_id、source_excerpt(题干在原文中的片段)。\n")
                .append("- archive_note：用户想记一条笔记。填 target_id/target_type/target_name/path/title/content。\n")
                .append("- create_discipline：用户明确要新建学科。填 name/title/content。\n")
                .append("- reply：闲聊、提问、信息不足需追问。填 text。\n\n");

        sb.append("【trigger】explicit=用户用了明确的记/存/录入指令；inferred=你判断值得归档但用户没明说。\n")
                .append("【confidence】0~1 小数，表示把握度。\n")
                .append("【严格模式 strict】目标不确定时优先 reply 追问；【宽松模式 loose】可适度 inferred。\n")
                .append("【当前模式】").append(mode).append('\n');

        sb.append("\n【输出格式 · 必须严格遵守】\n")
                .append("只输出如下 JSON，不要输出 Markdown 代码块、不要解释、不要多余文字：\n")
                .append("{\"reply\":\"给用户看的一句话\",\"actions\":[")
                .append("{\"type\":\"create_problem\",\"trigger\":\"explicit\",\"confidence\":0.9,")
                .append("\"title\":\"题目标题\",\"content\":\"题干原文\",\"question_type\":\"single\",")
                .append("\"options\":\"[\\\"A. xxx\\\",\\\"B. xxx\\\"]\",\"answer\":\"A\",\"explanation\":\"\",\"difficulty\":3,")
                .append("\"knowledge_point_id\":\"真实id或空\",\"knowledge_point_name\":\"名称\",\"source_excerpt\":\"题干片段\"}")
                .append("]}\n")
                .append("无归档意图时 actions 为空数组 []，用 reply 正常聊天。\n");

        sb.append("\n【现有结构】(id | 类型 | 名称 | 路径)\n");
        if (structure == null || structure.isBlank()) {
            sb.append("（当前为空）\n");
        } else {
            sb.append(structure);
        }
        if (historyHint != null && !historyHint.isEmpty()) {
            sb.append("\n【最近对话】\n").append(historyHint).append('\n');
        }
        return sb.toString();
    }

    private String historyHint(List<ArchiveDtos.HistoryItem> history) {
        if (history == null || history.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        List<ArchiveDtos.HistoryItem> recent = history.size() > MAX_HISTORY
                ? history.subList(history.size() - MAX_HISTORY, history.size()) : history;
        for (ArchiveDtos.HistoryItem h : recent) {
            if (h == null || h.content() == null || h.content().isBlank()) {
                continue;
            }
            String label = "assistant".equalsIgnoreCase(h.role()) ? "助手" : "用户";
            sb.append(label).append("：").append(clip(h.content(), 120)).append('\n');
        }
        return sb.toString().strip();
    }

    // ------------------------------------------------------------------ mapping

    /** 把 AI 草稿映射成前端预览；校验 id 真实性 + 题干来源，幻觉一律降级或标 warn。 */
    private ArchiveDtos.ArchiveActionView toView(AiDtos.StudyAction a,
                                                 Set<String> knownIds,
                                                 Map<String, String> kpNameById,
                                                 String userMessage) {
        if (a == null || a.type() == null) {
            return null;
        }
        String type = a.type();

        // ---- 录题草稿 ----
        if ("create_problem".equals(type)) {
            String content = a.content() == null ? "" : a.content().strip();
            if (content.isEmpty()) {
                return null;
            }
            String kpId = a.knowledgePointId() == null ? "" : a.knowledgePointId().strip();
            if (!kpId.isEmpty() && !knownIds.contains(kpId)) {
                log.warn("录题草稿含幻觉知识点 id={}，已清空", kpId);
                kpId = "";
            }
            String kpName = kpId.isEmpty()
                    ? (a.knowledgePointName() == null ? "" : a.knowledgePointName().strip())
                    : kpNameById.getOrDefault(kpId, nvl(a.knowledgePointName()));

            String sourceOk = sourceCheck(content, a.sourceExcerpt(), userMessage) ? "ok" : "warn";
            String qType = normalizeQuestionType(a.questionType());
            Integer diff = clampDifficulty(a.difficulty());

            return new ArchiveDtos.ArchiveActionView(
                    "create_problem", trigger(a.trigger()), confidence(a.confidence()),
                    "knowledge_point", kpId, kpName, kpName.isEmpty() ? "未指定知识点" : kpName,
                    orDefault(a.title(), "未命名题目"), content, false, false,
                    qType, orDefault(a.options(), "[]"), orDefault(a.answer(), ""),
                    orDefault(a.explanation(), ""), diff, sourceOk);
        }

        // ---- 归档 / 建学科 ----
        boolean createOnly = "create_discipline".equals(type);
        if (!createOnly && !"archive_note".equals(type)) {
            return null;
        }
        String ownerId = a.targetId() == null ? "" : a.targetId().strip();
        String name = a.targetName() == null ? "" : a.targetName().strip();
        String path = a.path() == null ? "" : a.path().strip();

        // 修正 owner 类型：AI 常把查到的知识点 id 标成 discipline，按真实 id 归属判断
        String ownerType = a.targetType() == null ? "discipline" : a.targetType();
        if (kpNameById.containsKey(ownerId)) {
            ownerType = "knowledge_point";
        } else if (!"subject".equals(ownerType) && !"chapter".equals(ownerType)
                && !"section".equals(ownerType)) {
            ownerType = "discipline";
        }

        boolean needCreate = createOnly;
        if (!createOnly && (ownerId.isEmpty() || !knownIds.contains(ownerId))) {
            needCreate = true;
            if (name.isEmpty()) {
                name = path;
            }
        }
        if (name.isEmpty()) {
            name = needCreate ? "新学科" : "未命名";
        }
        if (path.isEmpty()) {
            path = name;
        }
        String title = a.title() == null || a.title().isBlank()
                ? (createOnly ? "新建学科" : "未命名笔记") : a.title();
        return ArchiveDtos.ArchiveActionView.archive(
                type, trigger(a.trigger()), confidence(a.confidence()),
                ownerType, needCreate ? "" : ownerId, name, path,
                title, nvl(a.content()), needCreate, createOnly);
    }

    /** 题干来源校验：题干或 source_excerpt 是否出现在用户原文里（去空白后包含）。 */
    private boolean sourceCheck(String content, String excerpt, String userMessage) {
        String msg = compact(userMessage);
        if (msg.isEmpty()) {
            return false;
        }
        String target = content.length() >= 12 ? content.substring(0, 12) : content;
        if (msg.contains(compact(target))) {
            return true;
        }
        if (excerpt != null && !excerpt.isBlank()) {
            return msg.contains(compact(excerpt.length() >= 12 ? excerpt.substring(0, 12) : excerpt));
        }
        return false;
    }

    // ------------------------------------------------------------------ utils

    private String trigger(Object v) {
        String t = v == null ? "explicit" : String.valueOf(v).trim().toLowerCase(Locale.ROOT);
        return "inferred".equals(t) ? "inferred" : "explicit";
    }

    private Double confidence(Object v) {
        try {
            double c = v == null ? 0.8 : Double.parseDouble(v.toString());
            return Math.round(Math.max(0.0, Math.min(1.0, c)) * 100.0) / 100.0;
        } catch (Exception e) {
            return 0.8;
        }
    }

    private String normalizeQuestionType(String t) {
        if (t == null) {
            return "single";
        }
        String v = t.trim().toLowerCase(Locale.ROOT);
        return switch (v) {
            case "multiple", "judge", "blank", "short" -> v;
            default -> "single";
        };
    }

    private Integer clampDifficulty(Object v) {
        try {
            int d = v == null ? 3 : Integer.parseInt(v.toString());
            return Math.max(1, Math.min(5, d));
        } catch (Exception e) {
            return 3;
        }
    }

    private String compact(String v) {
        return v == null ? "" : v.replaceAll("\\s+", "");
    }

    private String clip(String v, int max) {
        if (v == null) {
            return "";
        }
        return v.length() <= max ? v : v.substring(0, max);
    }

    private String nvl(String v) {
        return v == null ? "" : v;
    }

    private String orDefault(String v, String def) {
        return v == null || v.isBlank() ? def : v;
    }
}

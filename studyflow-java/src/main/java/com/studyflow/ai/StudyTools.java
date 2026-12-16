package com.studyflow.ai;

import com.studyflow.dto.ProblemSearchRequest;
import com.studyflow.dto.ProblemSearchResponse;
import com.studyflow.dto.ProblemSearchResult;
import com.studyflow.entity.KnowledgePoint;
import com.studyflow.mapper.KnowledgePointMapper;
import com.studyflow.service.ProblemService;
import dev.langchain4j.agent.tool.Tool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

/**
 * 学习 Agent 的真实工具集（只读，绝不写库）。
 *
 * 这些 @Tool 方法由 LangChain4j AiServices 在推理循环中真正执行，
 * 执行结果作为 ToolExecutionResultMessage 回喂模型，模型据此再决策。
 * 这正是"单轮结构化输出"升级为"多轮真 Agent"的关键。
 *
 * 数据来源护栏：查重工具只返回题目 id + 标题摘要 + 相似度，
 * 不返回可复制的题干/答案正文，从工具层杜绝 AI 抄题库当新题。
 */
@Component
public class StudyTools {

    private static final Logger log = LoggerFactory.getLogger(StudyTools.class);
    private static final int MAX_TOOL_CHARS = 1200;

    private final ProblemService problemService;
    private final KnowledgePointMapper knowledgePointMapper;

    public StudyTools(ProblemService problemService, KnowledgePointMapper knowledgePointMapper) {
        this.problemService = problemService;
        this.knowledgePointMapper = knowledgePointMapper;
    }

    /**
     * 查重：检索题库里是否已有相似题目，仅返回 id / 标题摘要 / 相似度。
     * 只供模型判断"是否重复、是否要提示用户合并"，不得当作题目内容来源。
     */
    @Tool("在题库中检索与给定题干相似的已有题目，用于查重。只返回题目id、标题摘要和相似度，不包含完整题干和答案。参数 content 传用户提供的题干文本。")
    public String findSimilarQuestions(String content) {
        if (content == null || content.isBlank()) {
            return "未提供检索内容。";
        }
        try {
            ProblemSearchResponse res = problemService.search(new ProblemSearchRequest(content, 5));
            List<ProblemSearchResult> results = res.results();
            if (results == null || results.isEmpty()) {
                return "题库中没有检索到相似题目。";
            }
            StringBuilder sb = new StringBuilder("检索到 " + results.size() + " 道相似题（仅摘要，禁止复制其内容）：\n");
            for (ProblemSearchResult r : results) {
                sb.append("- id=").append(nvl(r.id()))
                        .append(" | 标题=").append(clip(r.title(), 24))
                        .append(" | 相似度=").append(String.format(Locale.ROOT, "%.2f", r.score()))
                        .append('\n');
            }
            return clip(sb.toString(), MAX_TOOL_CHARS);
        } catch (Exception e) {
            log.warn("查重工具执行失败：{}", e.getMessage());
            return "查重服务暂时不可用，可跳过查重继续。";
        }
    }

    /**
     * 知识点消歧：按名称/关键词查真实存在的知识点 id。
     * 查不到就明确说"未找到"，绝不返回虚构 id——这是防幻觉 id 的源头治理。
     */
    @Tool("按名称或关键词查询真实存在的知识点及其id和完整路径，用于把题目或笔记归到准确的知识点。参数 keyword 传名称关键词。若查不到会明确返回未找到，禁止编造id。")
    public String lookupKnowledgePoint(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return "未提供查询关键词。";
        }
        try {
            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<KnowledgePoint>()
                    .like(KnowledgePoint::getName, keyword.trim())
                    .last("LIMIT 8");
            List<KnowledgePoint> points = knowledgePointMapper.selectList(wrapper);
            if (points == null || points.isEmpty()) {
                return "未找到名称包含「" + clip(keyword, 20) + "」的知识点，不要编造id。";
            }
            StringBuilder sb = new StringBuilder("匹配到 " + points.size() + " 个真实知识点：\n");
            for (KnowledgePoint p : points) {
                sb.append("- id=").append(nvl(p.getId()))
                        .append(" | 名称=").append(clip(p.getName(), 24))
                        .append('\n');
            }
            return clip(sb.toString(), MAX_TOOL_CHARS);
        } catch (Exception e) {
            log.warn("知识点查询工具执行失败：{}", e.getMessage());
            return "知识点查询暂时不可用。";
        }
    }

    private static String nvl(String v) {
        return v == null ? "" : v;
    }

    private static String clip(String v, int max) {
        if (v == null) {
            return "";
        }
        return v.length() <= max ? v : v.substring(0, max) + "…";
    }
}

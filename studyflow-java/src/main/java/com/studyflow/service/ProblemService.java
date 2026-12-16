package com.studyflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyflow.common.ApiException;
import com.studyflow.dto.ProblemSearchRequest;
import com.studyflow.dto.ProblemSearchResponse;
import com.studyflow.dto.ProblemSearchResult;
import com.studyflow.dto.ProblemView;
import com.studyflow.dto.WriteDtos;
import com.studyflow.entity.Chapter;
import com.studyflow.entity.KnowledgePoint;
import com.studyflow.entity.Problem;
import com.studyflow.entity.Section;
import com.studyflow.entity.Subject;
import com.studyflow.mapper.ChapterMapper;
import com.studyflow.mapper.KnowledgePointMapper;
import com.studyflow.mapper.ProblemMapper;
import com.studyflow.mapper.SectionMapper;
import com.studyflow.mapper.SubjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class ProblemService {

    private static final Logger log = LoggerFactory.getLogger(ProblemService.class);

    private static final TypeReference<List<Object>> OPTIONS_TYPE = new TypeReference<>() {
    };

    private final ProblemMapper problemMapper;
    private final KnowledgePointMapper knowledgePointMapper;
    private final ChapterMapper chapterMapper;
    private final SubjectMapper subjectMapper;
    private final SectionMapper sectionMapper;
    private final ObjectMapper objectMapper;

    public ProblemService(ProblemMapper problemMapper,
                          KnowledgePointMapper knowledgePointMapper,
                          ChapterMapper chapterMapper,
                          SubjectMapper subjectMapper,
                          SectionMapper sectionMapper,
                          ObjectMapper objectMapper) {
        this.problemMapper = problemMapper;
        this.knowledgePointMapper = knowledgePointMapper;
        this.chapterMapper = chapterMapper;
        this.subjectMapper = subjectMapper;
        this.sectionMapper = sectionMapper;
        this.objectMapper = objectMapper;
    }

    public List<ProblemView> list(String knowledgePointId) {
        LambdaQueryWrapper<Problem> query = new LambdaQueryWrapper<>();
        if (knowledgePointId != null && !knowledgePointId.isEmpty()) {
            query.eq(Problem::getKnowledgePointId, knowledgePointId);
        }

        List<Problem> problems = problemMapper.selectList(query);
        List<ProblemView> views = new ArrayList<>(problems.size());
        for (Problem problem : problems) {
            views.add(toView(problem));
        }
        return views;
    }

    public ProblemView get(String problemId) {
        Problem problem = problemMapper.selectById(problemId);
        if (problem == null) {
            throw new ApiException(404, "题目不存在");
        }
        return toView(problem);
    }

    public ProblemView create(WriteDtos.ProblemRequest request) {
        Problem problem = new Problem();
        problem.setId("prob-" + shortId());
        problem.setTitle(request.title());
        problem.setContent(request.content());
        problem.setSource(request.source());
        problem.setTags(request.tags());
        problem.setKnowledgePointId(request.knowledgePointId());
        problem.setType("single");
        problem.setDifficulty(3);
        problem.setStatus("todo");
        problem.setCreatedAt(LocalDateTime.now());
        problemMapper.insert(problem);
        return toView(problem);
    }

    /**
     * 学习 Agent 录题专用：字段写全，并强校验知识点真实存在（NOT NULL 外键 + 防写错层级）。
     * 只有用户在预览卡点确认后才会走到这里——数据主权在 Java。
     */
    public ProblemView createFromAgent(WriteDtos.ProblemAgentRequest request) {
        if (request.content() == null || request.content().isBlank()) {
            throw new ApiException(400, "题干不能为空");
        }
        String kpId = request.knowledgePointId() == null ? "" : request.knowledgePointId().strip();
        if (kpId.isEmpty()) {
            // AI 未识别知识点时兜底到库里第一个真实知识点，保证链路不中断；
            // 归属可在预览卡显示、用户确认后入库，之后到题库里随时调整（可优化）。
            KnowledgePoint fallback = knowledgePointMapper.selectList(
                    new LambdaQueryWrapper<KnowledgePoint>().last("LIMIT 1"))
                    .stream().findFirst().orElse(null);
            if (fallback == null) {
                throw new ApiException(400, "题库还没有任何知识点，请先在题库里建立知识结构后再录入");
            }
            kpId = fallback.getId();
        } else if (knowledgePointMapper.selectById(kpId) == null) {
            throw new ApiException(400, "知识点不存在，请确认归属");
        }

        Problem problem = new Problem();
        problem.setId("prob-" + shortId());
        problem.setTitle(request.title() == null || request.title().isBlank()
                ? "未命名题目" : request.title());
        problem.setContent(request.content());
        problem.setKnowledgePointId(kpId);
        String qType = request.questionType();
        problem.setType(qType == null || qType.isBlank() ? "single" : qType);
        problem.setOptions(normalizeOptions(request.options()));
        problem.setAnswer(request.answer() == null ? "" : request.answer().strip());
        problem.setExplanation(request.explanation() == null ? "" : request.explanation());
        Integer diff = request.difficulty();
        problem.setDifficulty(diff == null ? 3 : Math.max(1, Math.min(5, diff)));
        problem.setStatus("todo");
        problem.setCreatedAt(LocalDateTime.now());
        problemMapper.insert(problem);
        log.info("Agent 录题写入成功：id={}, kp={}, type={}", problem.getId(), kpId, problem.getType());
        return toView(problem);
    }

    /** 校验 options 是合法 JSON 数组字符串，否则存空数组，避免脏数据。 */
    private String normalizeOptions(String raw) {
        if (raw == null || raw.isBlank()) {
            return "[]";
        }
        try {
            Object parsed = objectMapper.readValue(raw, Object.class);
            return parsed instanceof java.util.List ? raw : "[]";
        } catch (Exception e) {
            return "[]";
        }
    }

    public ProblemView update(String problemId, WriteDtos.ProblemRequest request) {
        Problem problem = problemMapper.selectById(problemId);
        if (problem == null) {
            throw new ApiException(404, "题目不存在");
        }
        problem.setTitle(request.title());
        problem.setContent(request.content());
        problem.setSource(request.source());
        problem.setTags(request.tags());
        problem.setKnowledgePointId(request.knowledgePointId());
        problemMapper.updateById(problem);
        return toView(problem);
    }

    /**
     * 本期以 MySQL 关键词检索替代 FAISS（方案 §14.11），响应结构保持旧版。
     */
    public ProblemSearchResponse search(ProblemSearchRequest request) {
        String query = request.query() == null ? "" : request.query();
        String matchText = query.trim();
        if (matchText.isEmpty()) {
            return new ProblemSearchResponse(query, 0, List.of());
        }

        int topK = request.effectiveTopK();
        if (topK == 0) {
            return new ProblemSearchResponse(query, 0, List.of());
        }

        // 多取一些候选，按标题命中优先排序后再截断
        int fetch = Math.min(Math.max(topK * 5, topK), 200);
        LambdaQueryWrapper<Problem> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(w -> w.like(Problem::getTitle, matchText)
                .or()
                .like(Problem::getContent, matchText));
        wrapper.last("LIMIT " + fetch);

        List<Problem> matched = problemMapper.selectList(wrapper);
        List<ProblemSearchResult> results = matched.stream()
                .map(problem -> toSearchResult(problem, matchText))
                .sorted(Comparator.comparingDouble(ProblemSearchResult::score).reversed())
                .limit(topK)
                .toList();

        return new ProblemSearchResponse(query, results.size(), results);
    }

    private ProblemView toView(Problem problem) {
        KnowledgePoint knowledgePoint = knowledgePoint(problem);
        Chapter chapter = chapterOf(knowledgePoint);
        Subject subject = chapter == null ? null
                : subject(chapter.getSubjectId());

        return new ProblemView(
                problem.getId(),
                problem.getTitle(),
                problem.getContent(),
                problem.getSource(),
                problem.getTags(),
                problem.getType(),
                parseOptions(problem.getOptions()),
                problem.getDifficulty(),
                problem.getStatus(),
                problem.getKnowledgePointId(),
                knowledgePoint == null ? null : knowledgePoint.getName(),
                chapter == null ? null : chapter.getId(),
                chapter == null ? null : chapter.getName(),
                subject == null ? null : subject.getId(),
                subject == null ? null : subject.getName(),
                problem.getCreatedAt());
    }

    private ProblemSearchResult toSearchResult(Problem problem, String matchText) {
        KnowledgePoint knowledgePoint = knowledgePoint(problem);
        Chapter chapter = chapterOf(knowledgePoint);
        Subject subject = chapter == null ? null
                : subject(chapter.getSubjectId());

        String title = problem.getTitle() == null ? "" : problem.getTitle();
        double score = title.toLowerCase(Locale.ROOT).contains(matchText.toLowerCase(Locale.ROOT))
                ? 1.0
                : 0.5;

        return new ProblemSearchResult(
                problem.getId(),
                problem.getTitle(),
                problem.getSource(),
                problem.getTags(),
                problem.getKnowledgePointId(),
                knowledgePoint == null ? null : knowledgePoint.getName(),
                chapter == null ? null : chapter.getName(),
                subject == null ? null : subject.getName(),
                problem.getStatus(),
                score);
    }

    /** 知识点现挂小节下，经 小节 -> 章节 上溯。 */
    private Chapter chapterOf(KnowledgePoint knowledgePoint) {
        if (knowledgePoint == null || knowledgePoint.getSectionId() == null) {
            return null;
        }
        Section section = sectionMapper.selectById(knowledgePoint.getSectionId());
        return section == null || section.getChapterId() == null
                ? null
                : chapter(section.getChapterId());
    }

    private KnowledgePoint knowledgePoint(Problem problem) {
        return problem.getKnowledgePointId() == null
                ? null
                : knowledgePointMapper.selectById(problem.getKnowledgePointId());
    }

    private Chapter chapter(String chapterId) {
        return chapterId == null ? null : chapterMapper.selectById(chapterId);
    }

    private Subject subject(String subjectId) {
        return subjectId == null ? null : subjectMapper.selectById(subjectId);
    }

    /** options 列存 JSON 文本；历史题目为空或非法时返回空数组。 */
    private List<Object> parseOptions(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        try {
            List<Object> parsed = objectMapper.readValue(raw, OPTIONS_TYPE);
            return parsed == null ? List.of() : parsed;
        } catch (JsonProcessingException ex) {
            return List.of();
        }
    }

    private static String shortId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }
}

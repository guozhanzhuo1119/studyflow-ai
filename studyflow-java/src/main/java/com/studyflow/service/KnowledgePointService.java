package com.studyflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.studyflow.common.ApiException;
import com.studyflow.dto.KnowledgePointView;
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
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class KnowledgePointService {

    private final KnowledgePointMapper knowledgePointMapper;
    private final SectionMapper sectionMapper;
    private final ChapterMapper chapterMapper;
    private final SubjectMapper subjectMapper;
    private final ProblemMapper problemMapper;

    public KnowledgePointService(KnowledgePointMapper knowledgePointMapper,
                                 SectionMapper sectionMapper,
                                 ChapterMapper chapterMapper,
                                 SubjectMapper subjectMapper,
                                 ProblemMapper problemMapper) {
        this.knowledgePointMapper = knowledgePointMapper;
        this.sectionMapper = sectionMapper;
        this.chapterMapper = chapterMapper;
        this.subjectMapper = subjectMapper;
        this.problemMapper = problemMapper;
    }

    /**
     * 支持按小节（section_id）或章节（chapter_id）筛选：
     * 按章节筛选时，返回该章节下所有小节的知识点，兼容旧前端的查询方式。
     */
    public List<KnowledgePointView> list(String chapterId, String sectionId) {
        LambdaQueryWrapper<KnowledgePoint> query = new LambdaQueryWrapper<>();
        if (sectionId != null && !sectionId.isEmpty()) {
            query.eq(KnowledgePoint::getSectionId, sectionId);
        } else if (chapterId != null && !chapterId.isEmpty()) {
            List<String> sectionIds = sectionMapper.selectList(
                            new LambdaQueryWrapper<Section>().eq(Section::getChapterId, chapterId))
                    .stream().map(Section::getId).toList();
            if (sectionIds.isEmpty()) {
                return List.of();
            }
            query.in(KnowledgePoint::getSectionId, sectionIds);
        }

        List<KnowledgePoint> knowledgePoints = knowledgePointMapper.selectList(query);
        List<KnowledgePointView> views = new ArrayList<>(knowledgePoints.size());
        for (KnowledgePoint knowledgePoint : knowledgePoints) {
            views.add(toView(knowledgePoint));
        }
        return views;
    }

    public KnowledgePointView get(String knowledgePointId) {
        KnowledgePoint knowledgePoint = knowledgePointMapper.selectById(knowledgePointId);
        if (knowledgePoint == null) {
            throw new ApiException(404, "知识点不存在");
        }
        return toView(knowledgePoint);
    }

    public KnowledgePointView create(WriteDtos.KnowledgePointRequest request) {
        Section section = request.sectionId() == null ? null : sectionMapper.selectById(request.sectionId());
        if (section == null) {
            throw new ApiException(404, "小节不存在");
        }
        KnowledgePoint knowledgePoint = new KnowledgePoint();
        knowledgePoint.setId("kp-" + shortId());
        knowledgePoint.setSectionId(request.sectionId());
        knowledgePoint.setName(request.name());
        knowledgePoint.setCreatedAt(LocalDateTime.now());
        knowledgePointMapper.insert(knowledgePoint);
        return toView(knowledgePoint);
    }

    public KnowledgePointView update(String knowledgePointId, WriteDtos.KnowledgePointRequest request) {
        KnowledgePoint knowledgePoint = knowledgePointMapper.selectById(knowledgePointId);
        if (knowledgePoint == null) {
            throw new ApiException(404, "知识点不存在");
        }
        if (request.sectionId() != null && !request.sectionId().isEmpty()) {
            Section section = sectionMapper.selectById(request.sectionId());
            if (section == null) {
                throw new ApiException(404, "小节不存在");
            }
            knowledgePoint.setSectionId(request.sectionId());
        }
        knowledgePoint.setName(request.name());
        knowledgePointMapper.updateById(knowledgePoint);
        return toView(knowledgePoint);
    }

    private KnowledgePointView toView(KnowledgePoint knowledgePoint) {
        Section section = knowledgePoint.getSectionId() == null
                ? null
                : sectionMapper.selectById(knowledgePoint.getSectionId());
        Chapter chapter = section == null || section.getChapterId() == null
                ? null
                : chapterMapper.selectById(section.getChapterId());
        Subject subject = chapter == null || chapter.getSubjectId() == null
                ? null
                : subjectMapper.selectById(chapter.getSubjectId());
        Long problemCount = problemMapper.selectCount(
                new LambdaQueryWrapper<Problem>().eq(Problem::getKnowledgePointId, knowledgePoint.getId()));
        return new KnowledgePointView(
                knowledgePoint.getId(),
                knowledgePoint.getSectionId(),
                section == null ? null : section.getName(),
                chapter == null ? null : chapter.getId(),
                chapter == null ? null : chapter.getName(),
                subject == null ? null : subject.getId(),
                subject == null ? null : subject.getName(),
                knowledgePoint.getName(),
                problemCount == null ? 0L : problemCount,
                knowledgePoint.getCreatedAt());
    }

    private static String shortId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }
}

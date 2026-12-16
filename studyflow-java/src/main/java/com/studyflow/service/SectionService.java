package com.studyflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.studyflow.common.ApiException;
import com.studyflow.dto.StructureDtos;
import com.studyflow.dto.WriteDtos;
import com.studyflow.entity.Chapter;
import com.studyflow.entity.KnowledgePoint;
import com.studyflow.entity.Section;
import com.studyflow.mapper.ChapterMapper;
import com.studyflow.mapper.KnowledgePointMapper;
import com.studyflow.mapper.SectionMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class SectionService {

    private final SectionMapper sectionMapper;
    private final ChapterMapper chapterMapper;
    private final KnowledgePointMapper knowledgePointMapper;

    public SectionService(SectionMapper sectionMapper,
                          ChapterMapper chapterMapper,
                          KnowledgePointMapper knowledgePointMapper) {
        this.sectionMapper = sectionMapper;
        this.chapterMapper = chapterMapper;
        this.knowledgePointMapper = knowledgePointMapper;
    }

    public List<StructureDtos.SectionView> list(String chapterId) {
        LambdaQueryWrapper<Section> query = new LambdaQueryWrapper<>();
        if (chapterId != null && !chapterId.isEmpty()) {
            query.eq(Section::getChapterId, chapterId);
        }
        query.orderByAsc(Section::getOrderNum).orderByAsc(Section::getCreatedAt);

        List<Section> sections = sectionMapper.selectList(query);
        List<StructureDtos.SectionView> views = new ArrayList<>(sections.size());
        for (Section section : sections) {
            views.add(toView(section));
        }
        return views;
    }

    public StructureDtos.SectionView get(String sectionId) {
        Section section = sectionMapper.selectById(sectionId);
        if (section == null) {
            throw new ApiException(404, "小节不存在");
        }
        return toView(section);
    }

    public StructureDtos.SectionView create(WriteDtos.SectionRequest request) {
        Chapter chapter = request.chapterId() == null ? null : chapterMapper.selectById(request.chapterId());
        if (chapter == null) {
            throw new ApiException(404, "章节不存在");
        }
        Section section = new Section();
        section.setId("sec-" + shortId());
        section.setChapterId(request.chapterId());
        section.setName(request.name());
        section.setOrderNum(request.orderNum() == null ? 0 : request.orderNum());
        section.setCreatedAt(LocalDateTime.now());
        sectionMapper.insert(section);
        return toView(section);
    }

    public StructureDtos.SectionView update(String sectionId, WriteDtos.SectionRequest request) {
        Section section = sectionMapper.selectById(sectionId);
        if (section == null) {
            throw new ApiException(404, "小节不存在");
        }
        if (request.chapterId() != null && !request.chapterId().isEmpty()) {
            Chapter chapter = chapterMapper.selectById(request.chapterId());
            if (chapter == null) {
                throw new ApiException(404, "章节不存在");
            }
            section.setChapterId(request.chapterId());
        }
        section.setName(request.name());
        section.setOrderNum(request.orderNum() == null ? 0 : request.orderNum());
        sectionMapper.updateById(section);
        return toView(section);
    }

    private StructureDtos.SectionView toView(Section section) {
        Chapter chapter = section.getChapterId() == null
                ? null
                : chapterMapper.selectById(section.getChapterId());
        Long knowledgePointCount = knowledgePointMapper.selectCount(
                new LambdaQueryWrapper<KnowledgePoint>().eq(KnowledgePoint::getSectionId, section.getId()));
        return new StructureDtos.SectionView(
                section.getId(),
                section.getChapterId(),
                chapter == null ? null : chapter.getName(),
                section.getName(),
                section.getOrderNum(),
                knowledgePointCount == null ? 0L : knowledgePointCount,
                section.getCreatedAt());
    }

    private static String shortId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }
}

package com.studyflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.studyflow.common.ApiException;
import com.studyflow.entity.Chapter;
import com.studyflow.entity.Discipline;
import com.studyflow.entity.KnowledgePoint;
import com.studyflow.entity.Problem;
import com.studyflow.entity.Section;
import com.studyflow.entity.StudyItem;
import com.studyflow.entity.Subject;
import com.studyflow.entity.Variant;
import com.studyflow.mapper.ChapterMapper;
import com.studyflow.mapper.DisciplineMapper;
import com.studyflow.mapper.KnowledgePointMapper;
import com.studyflow.mapper.ProblemMapper;
import com.studyflow.mapper.SectionMapper;
import com.studyflow.mapper.SubjectMapper;
import com.studyflow.mapper.VariantMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 手写级联删除（DDL 没有 ON DELETE CASCADE）：
 * Discipline -> Subject -> Chapter -> Section -> KnowledgePoint -> Problem -> Variant。
 * attempts / wrong_book / error_analyses 不随题目删除，与旧版一致。
 */
@Service
public class CascadeDeleteService {

    private final DisciplineMapper disciplineMapper;
    private final SubjectMapper subjectMapper;
    private final ChapterMapper chapterMapper;
    private final SectionMapper sectionMapper;
    private final KnowledgePointMapper knowledgePointMapper;
    private final ProblemMapper problemMapper;
    private final VariantMapper variantMapper;
    private final StudyItemService studyItemService;

    public CascadeDeleteService(DisciplineMapper disciplineMapper,
                                SubjectMapper subjectMapper,
                                ChapterMapper chapterMapper,
                                SectionMapper sectionMapper,
                                KnowledgePointMapper knowledgePointMapper,
                                ProblemMapper problemMapper,
                                VariantMapper variantMapper,
                                StudyItemService studyItemService) {
        this.disciplineMapper = disciplineMapper;
        this.subjectMapper = subjectMapper;
        this.chapterMapper = chapterMapper;
        this.sectionMapper = sectionMapper;
        this.knowledgePointMapper = knowledgePointMapper;
        this.problemMapper = problemMapper;
        this.variantMapper = variantMapper;
        this.studyItemService = studyItemService;
    }

    @Transactional
    public long deleteDiscipline(String disciplineId) {
        Discipline discipline = disciplineMapper.selectById(disciplineId);
        if (discipline == null) {
            throw new ApiException(404, "学科不存在");
        }

        List<String> subjectIds = subjectMapper.selectList(
                        new LambdaQueryWrapper<Subject>().eq(Subject::getDisciplineId, disciplineId))
                .stream().map(Subject::getId).toList();
        long deletedProblems = 0;
        for (String subjectId : subjectIds) {
            deletedProblems += deleteSubjectInternal(subjectId);
        }
        studyItemService.deleteByOwner(StudyItem.OWNER_DISCIPLINE, disciplineId);
        disciplineMapper.deleteById(disciplineId);
        return deletedProblems;
    }

    @Transactional
    public long deleteSubject(String subjectId) {
        Subject subject = subjectMapper.selectById(subjectId);
        if (subject == null) {
            throw new ApiException(404, "科目不存在");
        }
        return deleteSubjectInternal(subjectId);
    }

    @Transactional
    public long deleteChapter(String chapterId) {
        Chapter chapter = chapterMapper.selectById(chapterId);
        if (chapter == null) {
            throw new ApiException(404, "章节不存在");
        }

        List<String> sectionIds = sectionIdsByChapter(chapterId);
        long deletedProblems = deleteSectionsInternal(sectionIds);
        studyItemService.deleteByOwner(StudyItem.OWNER_CHAPTER, chapterId);
        chapterMapper.deleteById(chapterId);
        return deletedProblems;
    }

    @Transactional
    public long deleteSection(String sectionId) {
        Section section = sectionMapper.selectById(sectionId);
        if (section == null) {
            throw new ApiException(404, "小节不存在");
        }

        List<String> knowledgePointIds = knowledgePointIdsBySection(sectionId);
        List<String> problemIds = problemIdsByKnowledgePoints(knowledgePointIds);

        studyItemService.deleteByOwner(StudyItem.OWNER_SECTION, sectionId);
        deleteVariants(problemIds);
        deleteProblems(problemIds);
        deleteKnowledgePoints(knowledgePointIds);
        sectionMapper.deleteById(sectionId);
        return problemIds.size();
    }

    @Transactional
    public long deleteKnowledgePoint(String knowledgePointId) {
        KnowledgePoint knowledgePoint = knowledgePointMapper.selectById(knowledgePointId);
        if (knowledgePoint == null) {
            throw new ApiException(404, "知识点不存在");
        }

        List<String> problemIds = problemIdsByKnowledgePoint(knowledgePointId);

        studyItemService.deleteByOwner(StudyItem.OWNER_KNOWLEDGE_POINT, knowledgePointId);
        deleteVariants(problemIds);
        deleteProblems(problemIds);
        knowledgePointMapper.deleteById(knowledgePointId);
        return problemIds.size();
    }

    @Transactional
    public void deleteProblem(String problemId) {
        Problem problem = problemMapper.selectById(problemId);
        if (problem == null) {
            throw new ApiException(404, "题目不存在");
        }
        variantMapper.delete(new LambdaQueryWrapper<Variant>().eq(Variant::getProblemId, problemId));
        problemMapper.deleteById(problemId);
    }

    /** 删除单个科目下的全部内容（不含科目校验），供 deleteDiscipline 复用。 */
    private long deleteSubjectInternal(String subjectId) {
        List<String> chapterIds = chapterMapper.selectList(
                        new LambdaQueryWrapper<Chapter>().eq(Chapter::getSubjectId, subjectId))
                .stream().map(Chapter::getId).toList();
        long deletedProblems = 0;
        for (String chapterId : chapterIds) {
            List<String> sectionIds = sectionIdsByChapter(chapterId);
            deletedProblems += deleteSectionsInternal(sectionIds);
        }
        if (!chapterIds.isEmpty()) {
            chapterMapper.delete(new LambdaQueryWrapper<Chapter>().in(Chapter::getId, chapterIds));
        }
        studyItemService.deleteByOwner(StudyItem.OWNER_SUBJECT, subjectId);
        subjectMapper.deleteById(subjectId);
        return deletedProblems;
    }

    /** 删除一组小节及其下知识点/母题/变题，返回删除的母题数。 */
    private long deleteSectionsInternal(List<String> sectionIds) {
        if (sectionIds.isEmpty()) {
            return 0;
        }
        List<String> knowledgePointIds = knowledgePointMapper.selectList(
                        new LambdaQueryWrapper<KnowledgePoint>().in(KnowledgePoint::getSectionId, sectionIds))
                .stream().map(KnowledgePoint::getId).toList();
        List<String> problemIds = problemIdsByKnowledgePoints(knowledgePointIds);

        for (String sectionId : sectionIds) {
            studyItemService.deleteByOwner(StudyItem.OWNER_SECTION, sectionId);
        }
        deleteVariants(problemIds);
        deleteProblems(problemIds);
        deleteKnowledgePoints(knowledgePointIds);
        sectionMapper.delete(new LambdaQueryWrapper<Section>().in(Section::getId, sectionIds));
        return problemIds.size();
    }

    private List<String> sectionIdsByChapter(String chapterId) {
        return sectionMapper.selectList(new LambdaQueryWrapper<Section>()
                        .eq(Section::getChapterId, chapterId))
                .stream().map(Section::getId).toList();
    }

    private List<String> knowledgePointIdsBySection(String sectionId) {
        return knowledgePointMapper.selectList(new LambdaQueryWrapper<KnowledgePoint>()
                        .eq(KnowledgePoint::getSectionId, sectionId))
                .stream().map(KnowledgePoint::getId).toList();
    }

    private List<String> problemIdsByKnowledgePoints(List<String> knowledgePointIds) {
        if (knowledgePointIds.isEmpty()) {
            return List.of();
        }
        return problemMapper.selectList(new LambdaQueryWrapper<Problem>()
                        .in(Problem::getKnowledgePointId, knowledgePointIds))
                .stream().map(Problem::getId).toList();
    }

    private List<String> problemIdsByKnowledgePoint(String knowledgePointId) {
        return problemMapper.selectList(new LambdaQueryWrapper<Problem>()
                        .eq(Problem::getKnowledgePointId, knowledgePointId))
                .stream().map(Problem::getId).toList();
    }

    private void deleteVariants(List<String> problemIds) {
        if (!problemIds.isEmpty()) {
            variantMapper.delete(new LambdaQueryWrapper<Variant>()
                    .in(Variant::getProblemId, problemIds));
        }
    }

    private void deleteProblems(List<String> problemIds) {
        if (!problemIds.isEmpty()) {
            problemMapper.delete(new LambdaQueryWrapper<Problem>()
                    .in(Problem::getId, problemIds));
        }
    }

    private void deleteKnowledgePoints(List<String> knowledgePointIds) {
        if (!knowledgePointIds.isEmpty()) {
            knowledgePointMapper.delete(new LambdaQueryWrapper<KnowledgePoint>()
                    .in(KnowledgePoint::getId, knowledgePointIds));
        }
    }
}

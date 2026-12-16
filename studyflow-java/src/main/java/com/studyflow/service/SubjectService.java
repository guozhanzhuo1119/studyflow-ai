package com.studyflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.studyflow.common.ApiException;
import com.studyflow.dto.SubjectView;
import com.studyflow.dto.WriteDtos;
import com.studyflow.entity.Chapter;
import com.studyflow.entity.Discipline;
import com.studyflow.entity.Subject;
import com.studyflow.mapper.ChapterMapper;
import com.studyflow.mapper.DisciplineMapper;
import com.studyflow.mapper.SubjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class SubjectService {

    private final SubjectMapper subjectMapper;
    private final ChapterMapper chapterMapper;
    private final DisciplineMapper disciplineMapper;

    public SubjectService(SubjectMapper subjectMapper,
                          ChapterMapper chapterMapper,
                          DisciplineMapper disciplineMapper) {
        this.subjectMapper = subjectMapper;
        this.chapterMapper = chapterMapper;
        this.disciplineMapper = disciplineMapper;
    }

    public List<SubjectView> list(String disciplineId) {
        LambdaQueryWrapper<Subject> query = new LambdaQueryWrapper<>();
        if (disciplineId != null && !disciplineId.isEmpty()) {
            query.eq(Subject::getDisciplineId, disciplineId);
        }
        query.orderByAsc(Subject::getCreatedAt);
        List<Subject> subjects = subjectMapper.selectList(query);
        List<SubjectView> views = new ArrayList<>(subjects.size());
        for (Subject subject : subjects) {
            views.add(toView(subject));
        }
        return views;
    }

    public SubjectView get(String subjectId) {
        Subject subject = subjectMapper.selectById(subjectId);
        if (subject == null) {
            throw new ApiException(404, "科目不存在");
        }
        return toView(subject);
    }

    @Transactional
    public SubjectView create(WriteDtos.SubjectRequest request) {
        Discipline discipline = resolveDiscipline(request.disciplineId());
        Subject subject = new Subject();
        subject.setId("sub-" + shortId());
        subject.setDisciplineId(discipline.getId());
        subject.setName(request.name());
        subject.setDescription(request.description());
        subject.setCreatedAt(LocalDateTime.now());
        subjectMapper.insert(subject);
        return toView(subject);
    }

    public SubjectView update(String subjectId, WriteDtos.SubjectRequest request) {
        Subject subject = subjectMapper.selectById(subjectId);
        if (subject == null) {
            throw new ApiException(404, "科目不存在");
        }
        if (request.disciplineId() != null && !request.disciplineId().isEmpty()) {
            Discipline discipline = disciplineMapper.selectById(request.disciplineId());
            if (discipline == null) {
                throw new ApiException(404, "学科不存在");
            }
            subject.setDisciplineId(discipline.getId());
        }
        subject.setName(request.name());
        subject.setDescription(request.description());
        subjectMapper.updateById(subject);
        return toView(subject);
    }

    /**
     * 科目必须挂在某个学科下：未指定时落到排序最前的学科；
     * 一个学科都没有时自动建一个“默认学科”兜底。
     */
    private Discipline resolveDiscipline(String disciplineId) {
        if (disciplineId != null && !disciplineId.isEmpty()) {
            Discipline discipline = disciplineMapper.selectById(disciplineId);
            if (discipline == null) {
                throw new ApiException(404, "学科不存在");
            }
            return discipline;
        }
        Discipline first = disciplineMapper.selectList(
                new LambdaQueryWrapper<Discipline>()
                        .orderByAsc(Discipline::getOrderNum)
                        .orderByAsc(Discipline::getCreatedAt))
                .stream().findFirst().orElse(null);
        if (first != null) {
            return first;
        }
        Discipline fallback = new Discipline();
        fallback.setId("disc-" + shortId());
        fallback.setName("默认学科");
        fallback.setOrderNum(1);
        fallback.setCreatedAt(LocalDateTime.now());
        disciplineMapper.insert(fallback);
        return fallback;
    }

    private SubjectView toView(Subject subject) {
        Long chapterCount = chapterMapper.selectCount(
                new LambdaQueryWrapper<Chapter>().eq(Chapter::getSubjectId, subject.getId()));
        Discipline discipline = subject.getDisciplineId() == null
                ? null
                : disciplineMapper.selectById(subject.getDisciplineId());
        return new SubjectView(
                subject.getId(),
                subject.getDisciplineId(),
                discipline == null ? null : discipline.getName(),
                subject.getName(),
                subject.getDescription(),
                chapterCount == null ? 0L : chapterCount,
                subject.getCreatedAt());
    }

    private static String shortId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }
}

package com.studyflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.studyflow.dto.ProgressDtos;
import com.studyflow.entity.Attempt;
import com.studyflow.entity.Chapter;
import com.studyflow.entity.KnowledgePoint;
import com.studyflow.entity.Problem;
import com.studyflow.entity.Section;
import com.studyflow.entity.Subject;
import com.studyflow.mapper.AttemptMapper;
import com.studyflow.mapper.ChapterMapper;
import com.studyflow.mapper.KnowledgePointMapper;
import com.studyflow.mapper.ProblemMapper;
import com.studyflow.mapper.SectionMapper;
import com.studyflow.mapper.SubjectMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 学习进度聚合：按题库架构（学科 -> 章节 -> 知识点）统计做题进度。
 * 一次性读出全部结构表与 attempts，在内存里聚合，避免 N+1 查询。
 */
@Service
public class ProgressService {

    private final SubjectMapper subjectMapper;
    private final ChapterMapper chapterMapper;
    private final SectionMapper sectionMapper;
    private final KnowledgePointMapper knowledgePointMapper;
    private final ProblemMapper problemMapper;
    private final AttemptMapper attemptMapper;

    public ProgressService(SubjectMapper subjectMapper,
                           ChapterMapper chapterMapper,
                           SectionMapper sectionMapper,
                           KnowledgePointMapper knowledgePointMapper,
                           ProblemMapper problemMapper,
                           AttemptMapper attemptMapper) {
        this.subjectMapper = subjectMapper;
        this.chapterMapper = chapterMapper;
        this.sectionMapper = sectionMapper;
        this.knowledgePointMapper = knowledgePointMapper;
        this.problemMapper = problemMapper;
        this.attemptMapper = attemptMapper;
    }

    public ProgressDtos.ProgressResponse getProgress() {
        List<Subject> subjects = subjectMapper.selectList(
                new LambdaQueryWrapper<Subject>().orderByAsc(Subject::getCreatedAt));
        List<Chapter> chapters = chapterMapper.selectList(
                new LambdaQueryWrapper<Chapter>().orderByAsc(Chapter::getOrderNum));
        List<Section> sections = sectionMapper.selectList(null);
        List<KnowledgePoint> kps = knowledgePointMapper.selectList(null);
        List<Problem> problems = problemMapper.selectList(null);
        List<Attempt> attempts = attemptMapper.selectList(null);

        // problemId -> [总作答数, 答对数]
        Map<String, int[]> byProblem = new HashMap<>();
        for (Attempt a : attempts) {
            if (!"problem".equals(a.getTargetType()) || a.getTargetId() == null) continue;
            int[] c = byProblem.computeIfAbsent(a.getTargetId(), k -> new int[2]);
            c[0]++;
            if ("correct".equals(a.getResult())) c[1]++;
        }

        Map<String, List<Problem>> problemsByKp = problems.stream()
                .filter(p -> p.getKnowledgePointId() != null)
                .collect(Collectors.groupingBy(Problem::getKnowledgePointId));

        // sectionId -> chapterId
        Map<String, String> sectionToChapter = new HashMap<>();
        for (Section sec : sections) {
            if (sec.getId() != null && sec.getChapterId() != null) {
                sectionToChapter.put(sec.getId(), sec.getChapterId());
            }
        }
        // chapterId -> kps（知识点通过小节归属到章节）
        Map<String, List<KnowledgePoint>> kpsByChapter = new HashMap<>();
        for (KnowledgePoint k : kps) {
            String chapterId = k.getSectionId() == null ? null : sectionToChapter.get(k.getSectionId());
            if (chapterId != null) {
                kpsByChapter.computeIfAbsent(chapterId, x -> new ArrayList<>()).add(k);
            }
        }
        // subjectId -> chapters
        Map<String, List<Chapter>> chaptersBySubject = chapters.stream()
                .filter(c -> c.getSubjectId() != null)
                .collect(Collectors.groupingBy(Chapter::getSubjectId));

        List<ProgressDtos.SubjectProgress> subjectProgresses = new ArrayList<>();
        for (Subject s : subjects) {
            List<ProgressDtos.ChapterProgress> chapterProgresses = new ArrayList<>();
            for (Chapter c : chaptersBySubject.getOrDefault(s.getId(), List.of())) {
                List<ProgressDtos.KnowledgePointProgress> kpProgresses = new ArrayList<>();
                for (KnowledgePoint k : kpsByChapter.getOrDefault(c.getId(), List.of())) {
                    kpProgresses.add(aggregateKp(k.getId(), k.getName(),
                            problemsByKp.getOrDefault(k.getId(), List.of()), byProblem));
                }
                chapterProgresses.add(aggregateChapter(c.getId(), c.getName(), kpProgresses));
            }
            subjectProgresses.add(aggregateSubject(s.getId(), s.getName(), chapterProgresses));
        }

        return new ProgressDtos.ProgressResponse(aggregateSummary(subjectProgresses), subjectProgresses);
    }

    private ProgressDtos.KnowledgePointProgress aggregateKp(
            String id, String name, List<Problem> kpProblems, Map<String, int[]> byProblem) {
        int total = kpProblems.size();
        int attempted = 0, mastered = 0, totalAttempts = 0, correctAttempts = 0;
        for (Problem p : kpProblems) {
            int[] c = byProblem.get(p.getId());
            if (c == null) continue;
            totalAttempts += c[0];
            correctAttempts += c[1];
            if (c[0] > 0) attempted++;
            if (c[0] > 0 && c[1] * 1.0 / c[0] >= 0.6) mastered++;
        }
        return new ProgressDtos.KnowledgePointProgress(
                id, name, total, attempted, mastered, totalAttempts, correctAttempts, accuracy(totalAttempts, correctAttempts));
    }

    private ProgressDtos.ChapterProgress aggregateChapter(
            String id, String name, List<ProgressDtos.KnowledgePointProgress> kps) {
        int total = 0, attempted = 0, mastered = 0, totalAttempts = 0, correctAttempts = 0;
        for (ProgressDtos.KnowledgePointProgress k : kps) {
            total += k.totalProblems();
            attempted += k.attemptedProblems();
            mastered += k.masteredProblems();
            totalAttempts += k.totalAttempts();
            correctAttempts += k.correctAttempts();
        }
        return new ProgressDtos.ChapterProgress(
                id, name, total, attempted, mastered, totalAttempts, correctAttempts,
                accuracy(totalAttempts, correctAttempts), kps);
    }

    private ProgressDtos.SubjectProgress aggregateSubject(
            String id, String name, List<ProgressDtos.ChapterProgress> chapters) {
        int total = 0, attempted = 0, mastered = 0, totalAttempts = 0, correctAttempts = 0;
        for (ProgressDtos.ChapterProgress c : chapters) {
            total += c.totalProblems();
            attempted += c.attemptedProblems();
            mastered += c.masteredProblems();
            totalAttempts += c.totalAttempts();
            correctAttempts += c.correctAttempts();
        }
        return new ProgressDtos.SubjectProgress(
                id, name, total, attempted, mastered, totalAttempts, correctAttempts,
                accuracy(totalAttempts, correctAttempts), chapters);
    }

    private ProgressDtos.Summary aggregateSummary(List<ProgressDtos.SubjectProgress> subjects) {
        int total = 0, attempted = 0, mastered = 0, totalAttempts = 0, correctAttempts = 0;
        for (ProgressDtos.SubjectProgress s : subjects) {
            total += s.totalProblems();
            attempted += s.attemptedProblems();
            mastered += s.masteredProblems();
            totalAttempts += s.totalAttempts();
            correctAttempts += s.correctAttempts();
        }
        return new ProgressDtos.Summary(total, attempted, mastered, totalAttempts, correctAttempts,
                accuracy(totalAttempts, correctAttempts));
    }

    private static double accuracy(int totalAttempts, int correctAttempts) {
        return totalAttempts == 0 ? 0.0 : round4((double) correctAttempts / totalAttempts);
    }

    private static double round4(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}

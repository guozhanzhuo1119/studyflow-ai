package com.studyflow.dto;

import java.util.List;

/**
 * 学习进度：按题库架构（学科 -> 章节 -> 知识点）聚合的作答进度。
 */
public final class ProgressDtos {

    private ProgressDtos() {
    }

    /** 全局汇总 */
    public record Summary(
            int totalProblems,
            int attemptedProblems,
            int masteredProblems,
            int totalAttempts,
            int correctAttempts,
            double accuracy
    ) {
    }

    /** 知识点进度 */
    public record KnowledgePointProgress(
            String id,
            String name,
            int totalProblems,
            int attemptedProblems,
            int masteredProblems,
            int totalAttempts,
            int correctAttempts,
            double accuracy
    ) {
    }

    /** 章节进度（含其下知识点） */
    public record ChapterProgress(
            String id,
            String name,
            int totalProblems,
            int attemptedProblems,
            int masteredProblems,
            int totalAttempts,
            int correctAttempts,
            double accuracy,
            List<KnowledgePointProgress> knowledgePoints
    ) {
    }

    /** 学科进度（含其下章节） */
    public record SubjectProgress(
            String id,
            String name,
            int totalProblems,
            int attemptedProblems,
            int masteredProblems,
            int totalAttempts,
            int correctAttempts,
            double accuracy,
            List<ChapterProgress> chapters
    ) {
    }

    public record ProgressResponse(
            Summary summary,
            List<SubjectProgress> subjects
    ) {
    }
}

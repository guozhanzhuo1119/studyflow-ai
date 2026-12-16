package com.studyflow.dto;

import java.time.LocalDateTime;

/**
 * 对齐旧版 routers/subjects.py 的 _serialize，并补充学科归属字段。
 */
public record SubjectView(
        String id,
        String disciplineId,
        String disciplineName,
        String name,
        String description,
        long chapterCount,
        LocalDateTime createdAt
) {
}

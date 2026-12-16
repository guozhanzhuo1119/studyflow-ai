package com.studyflow.dto;

import java.time.LocalDateTime;

/**
 * 对齐旧版 routers/knowledge_points.py 的 _serialize，并适配小节层级：
 * 知识点现挂小节（section_id）下，chapter/subject 字段沿小节上溯得出，供旧前端兼容。
 */
public record KnowledgePointView(
        String id,
        String sectionId,
        String sectionName,
        String chapterId,
        String chapterName,
        String subjectId,
        String subjectName,
        String name,
        long problemCount,
        LocalDateTime createdAt
) {
}

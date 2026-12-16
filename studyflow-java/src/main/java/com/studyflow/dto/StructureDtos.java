package com.studyflow.dto;

import java.time.LocalDateTime;

/**
 * 学科 / 小节两个新层级的视图对象。
 * 全局 JSON 命名为 snake_case（discipline_id、section_id 等）。
 */
public final class StructureDtos {

    private StructureDtos() {
    }

    public record DisciplineView(
            String id,
            String name,
            String description,
            Integer orderNum,
            long subjectCount,
            LocalDateTime createdAt
    ) {
    }

    public record SectionView(
            String id,
            String chapterId,
            String chapterName,
            String name,
            Integer orderNum,
            long knowledgePointCount,
            LocalDateTime createdAt
    ) {
    }
}

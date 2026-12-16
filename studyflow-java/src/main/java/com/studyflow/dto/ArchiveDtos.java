package com.studyflow.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.List;

/** 首页灵感归档 Agent 的前后端契约。 */
public final class ArchiveDtos {

    private ArchiveDtos() {
    }

    public record HistoryItem(String role, String content) {
    }

    public record ArchiveChatRequest(
            @NotBlank(message = "消息不能为空") String message,
            String mode,
            List<HistoryItem> history
    ) {
    }

    /** 结构化预览动作；前端据此渲染预览卡，用户确认后才真正写入。 */
    public record ArchiveActionView(
            String type,            // archive_note | create_discipline | create_problem
            String trigger,         // explicit | inferred
            Double confidence,
            String ownerType,       // discipline | subject | knowledge_point
            String ownerId,
            String targetName,
            String pathLabel,
            String title,
            String content,
            Boolean needCreate,
            Boolean createOnly,
            // ---- 录题预览字段（type=create_problem 时有效）----
            String questionType,    // single | multiple | judge | blank | short
            String options,         // 选项 JSON 数组字符串
            String answer,
            String explanation,
            Integer difficulty,
            String sourceOk         // ok | warn：题干是否逐字来自用户输入
    ) {
        /** 归档/建学科动作的便捷构造（录题字段留空）。 */
        public static ArchiveActionView archive(String type, String trigger, Double confidence,
                                                String ownerType, String ownerId, String targetName,
                                                String pathLabel, String title, String content,
                                                Boolean needCreate, Boolean createOnly) {
            return new ArchiveActionView(type, trigger, confidence, ownerType, ownerId,
                    targetName, pathLabel, title, content, needCreate, createOnly,
                    null, null, null, null, null, "ok");
        }
    }

    public record ArchiveChatResponse(
            String reply,
            List<ArchiveActionView> actions
    ) {
    }
}

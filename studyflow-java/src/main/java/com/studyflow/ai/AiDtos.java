package com.studyflow.ai;

import java.util.List;

/**
 * 归档 Agent 的数据契约。
 * 教材解析、变式题已从项目中移除，只保留首页灵感归档所需结构。
 */
public final class AiDtos {

    private AiDtos() {
    }

    // ---------- 灵感归档 Agent ----------

    public record ArchiveStructureItem(
            String id,
            String type,
            String name,
            String path
    ) {
    }

    public record ArchiveHistoryItem(String role, String content) {
    }

    public record ArchiveRequest(
            String message,
            String mode,
            List<ArchiveStructureItem> structure,
            List<ArchiveHistoryItem> history
    ) {
    }

    public record ArchiveTarget(
            String ownerType,
            String ownerId,
            String name,
            String path
    ) {
    }

    public record ArchiveAction(
            String type,
            String trigger,
            Double confidence,
            String title,
            String content,
            ArchiveTarget target
    ) {
    }

    public record ArchiveData(String reply, List<ArchiveAction> actions) {
    }

    // ---------- AiServices 高级 API：真 Agent 多轮循环 ----------

    /** 模型最终结构化回答：一句人话 + 若干预览草稿（不写库）。 */
    public record StudyReply(String reply, List<StudyAction> actions) {
        public List<StudyAction> safeActions() {
            return actions == null ? List.of() : actions;
        }
    }

    /**
     * 统一草稿动作。type 取值：
     * create_problem / archive_note / create_discipline / reply。
     * 字段为可选，模型按动作类型填对应字段，缺失即忽略。
     */
    public record StudyAction(
            String type,
            String trigger,
            Double confidence,
            // 归档类字段
            String targetId,
            String targetType,
            String targetName,
            String path,
            String title,
            String content,
            String name,
            String text,
            // 录题类字段
            String questionType,
            String options,
            String answer,
            String explanation,
            String difficulty,
            String knowledgePointId,
            String knowledgePointName,
            String sourceExcerpt
    ) {
    }
}

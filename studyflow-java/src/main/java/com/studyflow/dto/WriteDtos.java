package com.studyflow.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public final class WriteDtos {

    private WriteDtos() {
    }

    public record SubjectRequest(String name, String description, String disciplineId) {
    }

    public record DisciplineRequest(String name, String description, Integer orderNum) {
    }

    public record ChapterRequest(String subjectId, String name, Integer orderNum) {
    }

    public record SectionRequest(String chapterId, String name, Integer orderNum) {
    }

    public record KnowledgePointRequest(String sectionId, String name) {
    }

    /** 学习条目（文本笔记）请求；文件上传走 multipart，不用这个。 */
    public record StudyItemRequest(String name,
                                   @JsonProperty("owner_type") String ownerType,
                                   @JsonProperty("owner_id") String ownerId,
                                   String content,
                                   @JsonProperty("order_num") Integer orderNum) {
    }

    public record ProblemRequest(String title, String content, String source, String tags,
                                 String knowledgePointId) {
    }

    /** 学习 Agent 录题提交：字段写全（题型/选项/答案/解析/难度/知识点）。 */
    public record ProblemAgentRequest(
            String title,
            String content,
            @JsonProperty("question_type") String questionType,
            String options,
            String answer,
            String explanation,
            Integer difficulty,
            @JsonProperty("knowledge_point_id") String knowledgePointId
    ) {
    }

    public record DeleteResponse(String message,
                                 @JsonProperty("deletedProblems") long deletedProblems) {
    }

    public record SubjectDeleteResponse(int code,
                                        String message,
                                        @JsonProperty("deletedProblems") long deletedProblems) {
    }
}

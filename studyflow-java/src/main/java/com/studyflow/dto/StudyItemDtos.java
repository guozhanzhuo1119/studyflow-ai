package com.studyflow.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

public final class StudyItemDtos {

    private StudyItemDtos() {
    }

    public record StudyItemView(String id,
                                @JsonProperty("owner_type") String ownerType,
                                @JsonProperty("owner_id") String ownerId,
                                String name,
                                String type,
                                String content,
                                @JsonProperty("file_path") String filePath,
                                @JsonProperty("file_name") String fileName,
                                @JsonProperty("order_num") Integer orderNum,
                                LocalDateTime createdAt,
                                LocalDateTime updatedAt) {
    }
}

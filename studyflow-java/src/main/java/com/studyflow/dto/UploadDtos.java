package com.studyflow.dto;

/**
 * 上传相关的返回体。
 * 题目/变题正文里的图片先上传拿到 URL，再以 Markdown 图片语法写回 content。
 */
public final class UploadDtos {

    private UploadDtos() {
    }

    public record ImageUploadResponse(String url, String fileName, long size) {
    }
}

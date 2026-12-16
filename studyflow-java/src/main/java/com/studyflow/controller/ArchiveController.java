package com.studyflow.controller;

import com.studyflow.dto.ArchiveDtos;
import com.studyflow.service.ArchiveService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 首页「心月狐 · 对话归档」入口：自然语言 -> 结构化归档预览（不写库）。 */
@RestController
@RequestMapping("/api/archive")
public class ArchiveController {

    private final ArchiveService archiveService;

    public ArchiveController(ArchiveService archiveService) {
        this.archiveService = archiveService;
    }

    @PostMapping("/chat")
    public ArchiveDtos.ArchiveChatResponse chat(@Valid @RequestBody ArchiveDtos.ArchiveChatRequest request) {
        return archiveService.chat(request);
    }
}

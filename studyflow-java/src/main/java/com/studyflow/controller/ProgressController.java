package com.studyflow.controller;

import com.studyflow.dto.ProgressDtos;
import com.studyflow.service.ProgressService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/progress")
public class ProgressController {

    private final ProgressService progressService;

    public ProgressController(ProgressService progressService) {
        this.progressService = progressService;
    }

    @GetMapping
    public ProgressDtos.ProgressResponse getProgress() {
        return progressService.getProgress();
    }
}

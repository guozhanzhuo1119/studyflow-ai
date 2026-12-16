package com.studyflow.controller;

import com.studyflow.dto.StructureDtos;
import com.studyflow.dto.WriteDtos;
import com.studyflow.service.CascadeDeleteService;
import com.studyflow.service.SectionService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/sections")
public class SectionController {

    private final SectionService sectionService;
    private final CascadeDeleteService cascadeDeleteService;

    public SectionController(SectionService sectionService,
                             CascadeDeleteService cascadeDeleteService) {
        this.sectionService = sectionService;
        this.cascadeDeleteService = cascadeDeleteService;
    }

    @GetMapping
    public List<StructureDtos.SectionView> list(
            @RequestParam(value = "chapter_id", required = false) String chapterId) {
        return sectionService.list(chapterId);
    }

    @GetMapping("/{sectionId}")
    public StructureDtos.SectionView get(@PathVariable String sectionId) {
        return sectionService.get(sectionId);
    }

    @PostMapping
    public StructureDtos.SectionView create(@RequestBody WriteDtos.SectionRequest request) {
        return sectionService.create(request);
    }

    @PutMapping("/{sectionId}")
    public StructureDtos.SectionView update(@PathVariable String sectionId,
                                            @RequestBody WriteDtos.SectionRequest request) {
        return sectionService.update(sectionId, request);
    }

    @DeleteMapping("/{sectionId}")
    public WriteDtos.DeleteResponse delete(@PathVariable String sectionId) {
        long deletedProblems = cascadeDeleteService.deleteSection(sectionId);
        return new WriteDtos.DeleteResponse("删除成功", deletedProblems);
    }
}

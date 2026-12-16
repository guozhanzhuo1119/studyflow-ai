package com.studyflow.controller;

import com.studyflow.dto.StructureDtos;
import com.studyflow.dto.WriteDtos;
import com.studyflow.service.CascadeDeleteService;
import com.studyflow.service.DisciplineService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/disciplines")
public class DisciplineController {

    private final DisciplineService disciplineService;
    private final CascadeDeleteService cascadeDeleteService;

    public DisciplineController(DisciplineService disciplineService,
                                CascadeDeleteService cascadeDeleteService) {
        this.disciplineService = disciplineService;
        this.cascadeDeleteService = cascadeDeleteService;
    }

    @GetMapping
    public List<StructureDtos.DisciplineView> list() {
        return disciplineService.list();
    }

    @GetMapping("/{disciplineId}")
    public StructureDtos.DisciplineView get(@PathVariable String disciplineId) {
        return disciplineService.get(disciplineId);
    }

    @PostMapping
    public StructureDtos.DisciplineView create(@RequestBody WriteDtos.DisciplineRequest request) {
        return disciplineService.create(request);
    }

    @PutMapping("/{disciplineId}")
    public StructureDtos.DisciplineView update(@PathVariable String disciplineId,
                                               @RequestBody WriteDtos.DisciplineRequest request) {
        return disciplineService.update(disciplineId, request);
    }

    @DeleteMapping("/{disciplineId}")
    public WriteDtos.DeleteResponse delete(@PathVariable String disciplineId) {
        long deletedProblems = cascadeDeleteService.deleteDiscipline(disciplineId);
        return new WriteDtos.DeleteResponse("删除成功", deletedProblems);
    }
}

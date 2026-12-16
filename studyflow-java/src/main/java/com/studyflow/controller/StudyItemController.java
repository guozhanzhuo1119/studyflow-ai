package com.studyflow.controller;

import com.studyflow.dto.StudyItemDtos;
import com.studyflow.dto.WriteDtos;
import com.studyflow.service.StudyItemService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 学习条目：任意层级下的文本笔记、图片、PDF、文档，与子层级并列。
 */
@RestController
@RequestMapping("/api/study-items")
public class StudyItemController {

    private final StudyItemService studyItemService;

    public StudyItemController(StudyItemService studyItemService) {
        this.studyItemService = studyItemService;
    }

    @GetMapping
    public List<StudyItemDtos.StudyItemView> list(
            @RequestParam(value = "owner_type", required = false) String ownerType,
            @RequestParam(value = "owner_id", required = false) String ownerId) {
        return studyItemService.list(ownerType, ownerId);
    }

    @GetMapping("/{id}")
    public StudyItemDtos.StudyItemView get(@PathVariable String id) {
        return studyItemService.get(id);
    }

    /** 新建文本笔记（JSON）。 */
    @PostMapping("/text")
    public StudyItemDtos.StudyItemView createText(@RequestBody WriteDtos.StudyItemRequest request) {
        return studyItemService.createText(request);
    }

    /** 上传文件条目（multipart）：图片/PDF/任意文档，按内容自动分类。 */
    @PostMapping(value = "/file", consumes = "multipart/form-data")
    public StudyItemDtos.StudyItemView createFile(
            @RequestParam("name") String name,
            @RequestParam("owner_type") String ownerType,
            @RequestParam("owner_id") String ownerId,
            @RequestParam(value = "order_num", required = false) Integer orderNum,
            @RequestPart("file") MultipartFile file) {
        return studyItemService.createFile(name, ownerType, ownerId, orderNum, file);
    }

    @PutMapping("/{id}")
    public StudyItemDtos.StudyItemView update(@PathVariable String id,
                                              @RequestBody WriteDtos.StudyItemRequest request) {
        return studyItemService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public WriteDtos.DeleteResponse delete(@PathVariable String id) {
        studyItemService.delete(id);
        return new WriteDtos.DeleteResponse("删除成功", 0);
    }
}

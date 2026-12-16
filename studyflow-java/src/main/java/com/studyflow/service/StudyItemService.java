package com.studyflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.studyflow.common.ApiException;
import com.studyflow.dto.StudyItemDtos;
import com.studyflow.dto.WriteDtos;
import com.studyflow.entity.Chapter;
import com.studyflow.entity.Discipline;
import com.studyflow.entity.KnowledgePoint;
import com.studyflow.entity.Section;
import com.studyflow.entity.StudyItem;
import com.studyflow.entity.Subject;
import com.studyflow.mapper.ChapterMapper;
import com.studyflow.mapper.DisciplineMapper;
import com.studyflow.mapper.KnowledgePointMapper;
import com.studyflow.mapper.SectionMapper;
import com.studyflow.mapper.StudyItemMapper;
import com.studyflow.mapper.SubjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 学习条目：任意层级下的内容文件。
 * 文本笔记直接存库；图片/PDF/文档存本地 uploads/study-items/，经 /uploads/** 静态映射访问。
 * 挂载泛化为 owner_type + owner_id：学科/科目/章节/小节/知识点任一层都可以直接插文件。
 */
@Service
public class StudyItemService {

    private static final Logger log = LoggerFactory.getLogger(StudyItemService.class);
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/png", "image/jpeg", "image/gif", "image/webp", "image/bmp");
    private static final long MAX_FILE_SIZE = 100L * 1024 * 1024;

    private final StudyItemMapper studyItemMapper;
    private final DisciplineMapper disciplineMapper;
    private final SubjectMapper subjectMapper;
    private final ChapterMapper chapterMapper;
    private final SectionMapper sectionMapper;
    private final KnowledgePointMapper knowledgePointMapper;
    private final Path itemsDir;

    public StudyItemService(StudyItemMapper studyItemMapper,
                            DisciplineMapper disciplineMapper,
                            SubjectMapper subjectMapper,
                            ChapterMapper chapterMapper,
                            SectionMapper sectionMapper,
                            KnowledgePointMapper knowledgePointMapper,
                            @Value("${studyflow.uploads-dir:uploads}") String uploadsDir) {
        this.studyItemMapper = studyItemMapper;
        this.disciplineMapper = disciplineMapper;
        this.subjectMapper = subjectMapper;
        this.chapterMapper = chapterMapper;
        this.sectionMapper = sectionMapper;
        this.knowledgePointMapper = knowledgePointMapper;
        this.itemsDir = Paths.get(uploadsDir).toAbsolutePath().normalize().resolve("study-items");
    }

    public List<StudyItemDtos.StudyItemView> list(String ownerType, String ownerId) {
        // 必须同时给出 owner_type + owner_id：缺任意一个就返回空列表。
        // 之前缺参数时不加条件，等于把整库条目都返回给前端（表现为新小节"自带"别人的文件）。
        if (ownerType == null || ownerType.isBlank() || ownerId == null || ownerId.isBlank()) {
            return List.of();
        }
        LambdaQueryWrapper<StudyItem> query = new LambdaQueryWrapper<StudyItem>()
                .eq(StudyItem::getOwnerType, ownerType)
                .eq(StudyItem::getOwnerId, ownerId)
                .orderByAsc(StudyItem::getOrderNum)
                .orderByAsc(StudyItem::getCreatedAt);
        List<StudyItem> items = studyItemMapper.selectList(query);
        List<StudyItemDtos.StudyItemView> views = new ArrayList<>(items.size());
        for (StudyItem item : items) {
            views.add(toView(item));
        }
        return views;
    }

    public StudyItemDtos.StudyItemView get(String id) {
        return toView(requireItem(id));
    }

    /** 新建文本笔记。 */
    public StudyItemDtos.StudyItemView createText(WriteDtos.StudyItemRequest request) {
        Mount mount = resolveMount(request.ownerType(), request.ownerId());
        StudyItem item = baseItem(request.name(), StudyItem.TYPE_TEXT, mount, request.orderNum());
        item.setContent(request.content() == null ? "" : request.content());
        studyItemMapper.insert(item);
        return toView(item);
    }

    /**
     * 上传文件条目：按 MIME/扩展名自动分类——图片→image、PDF→pdf、其余→file。
     */
    public StudyItemDtos.StudyItemView createFile(String name,
                                                  String ownerType,
                                                  String ownerId,
                                                  Integer orderNum,
                                                  MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(400, "请选择要上传的文件");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new ApiException(400, "文件不能超过 100MB");
        }
        Mount mount = resolveMount(ownerType, ownerId);

        String original = StringUtils.cleanPath(
                file.getOriginalFilename() == null ? "file" : file.getOriginalFilename());
        String ext = "";
        int dot = original.lastIndexOf('.');
        if (dot >= 0 && dot < original.length() - 1) {
            ext = original.substring(dot).toLowerCase();
        }

        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase();
        String type;
        if (ALLOWED_IMAGE_TYPES.contains(contentType) || ext.matches("\\.(png|jpg|jpeg|gif|webp|bmp)")) {
            type = StudyItem.TYPE_IMAGE;
        } else if (contentType.contains("pdf") || ext.equals(".pdf")) {
            type = StudyItem.TYPE_PDF;
        } else {
            // 任意文档（docx/xlsx/md/txt/…）统一按 file 处理，前端提供下载
            type = StudyItem.TYPE_FILE;
        }

        String storedName = "item-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12) + ext;
        try {
            Files.createDirectories(itemsDir);
            Path target = itemsDir.resolve(storedName).normalize();
            // 防目录穿越：落盘路径必须在 study-items 目录内
            if (!target.startsWith(itemsDir)) {
                throw new ApiException(400, "非法文件名");
            }
            try (var in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            log.error("保存文件失败", ex);
            throw new ApiException(500, "文件保存失败，请重试");
        }

        StudyItem item = baseItem(name, type, mount, orderNum);
        item.setFilePath("/uploads/study-items/" + storedName);
        item.setFileName(original);
        studyItemMapper.insert(item);
        return toView(item);
    }

    public StudyItemDtos.StudyItemView update(String id, WriteDtos.StudyItemRequest request) {
        StudyItem item = requireItem(id);
        if (request.name() != null && !request.name().isBlank()) {
            item.setName(request.name());
        }
        if (StudyItem.TYPE_TEXT.equals(item.getType()) && request.content() != null) {
            item.setContent(request.content());
        }
        if (request.orderNum() != null) {
            item.setOrderNum(request.orderNum());
        }
        item.setUpdatedAt(LocalDateTime.now());
        studyItemMapper.updateById(item);
        return toView(item);
    }

    /** 删除条目；文件条目同时清理磁盘文件（失败仅记日志，不阻断）。 */
    public void delete(String id) {
        StudyItem item = requireItem(id);
        studyItemMapper.deleteById(id);
        removeFileQuietly(item);
    }

    /** 级联删除：给 CascadeDeleteService 用，按挂载层清理。 */
    public long deleteByOwner(String ownerType, String ownerId) {
        List<StudyItem> items = studyItemMapper.selectList(new LambdaQueryWrapper<StudyItem>()
                .eq(StudyItem::getOwnerType, ownerType)
                .eq(StudyItem::getOwnerId, ownerId));
        for (StudyItem item : items) {
            studyItemMapper.deleteById(item.getId());
            removeFileQuietly(item);
        }
        return items.size();
    }

    private void removeFileQuietly(StudyItem item) {
        if (StudyItem.TYPE_TEXT.equals(item.getType())
                || item.getFilePath() == null
                || !item.getFilePath().startsWith("/uploads/study-items/")) {
            return;
        }
        String fileName = item.getFilePath().substring("/uploads/study-items/".length());
        Path target = itemsDir.resolve(fileName).normalize();
        if (target.startsWith(itemsDir)) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException ex) {
                log.warn("清理文件失败：{}", target, ex);
            }
        }
    }

    private record Mount(String ownerType, String ownerId) {
    }

    /** 校验挂载点存在：owner_type ∈ {discipline, subject, chapter, section, knowledge_point}。 */
    private Mount resolveMount(String ownerType, String ownerId) {
        boolean hasOwner = ownerType != null && !ownerType.isEmpty()
                && ownerId != null && !ownerId.isEmpty();
        if (!hasOwner) {
            throw new ApiException(400, "必须指定挂载层级（owner_type + owner_id）");
        }
        switch (ownerType) {
            case StudyItem.OWNER_DISCIPLINE -> {
                if (disciplineMapper.selectById(ownerId) == null) throw new ApiException(404, "学科不存在");
            }
            case StudyItem.OWNER_SUBJECT -> {
                if (subjectMapper.selectById(ownerId) == null) throw new ApiException(404, "科目不存在");
            }
            case StudyItem.OWNER_CHAPTER -> {
                if (chapterMapper.selectById(ownerId) == null) throw new ApiException(404, "章节不存在");
            }
            case StudyItem.OWNER_SECTION -> {
                if (sectionMapper.selectById(ownerId) == null) throw new ApiException(404, "小节不存在");
            }
            case StudyItem.OWNER_KNOWLEDGE_POINT -> {
                if (knowledgePointMapper.selectById(ownerId) == null) throw new ApiException(404, "知识点不存在");
            }
            default -> throw new ApiException(400, "不支持的挂载层级：" + ownerType);
        }
        return new Mount(ownerType, ownerId);
    }

    private StudyItem baseItem(String name, String type, Mount mount, Integer orderNum) {
        if (name == null || name.isBlank()) {
            throw new ApiException(400, "请填写条目名称");
        }
        StudyItem item = new StudyItem();
        item.setId("si-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8));
        item.setOwnerType(mount.ownerType());
        item.setOwnerId(mount.ownerId());
        item.setName(name.trim());
        item.setType(type);
        item.setOrderNum(orderNum == null ? 0 : orderNum);
        LocalDateTime now = LocalDateTime.now();
        item.setCreatedAt(now);
        item.setUpdatedAt(now);
        return item;
    }

    private StudyItem requireItem(String id) {
        StudyItem item = studyItemMapper.selectById(id);
        if (item == null) {
            throw new ApiException(404, "学习条目不存在");
        }
        return item;
    }

    private StudyItemDtos.StudyItemView toView(StudyItem item) {
        return new StudyItemDtos.StudyItemView(
                item.getId(),
                item.getOwnerType(),
                item.getOwnerId(),
                item.getName(),
                item.getType(),
                item.getContent(),
                item.getFilePath(),
                item.getFileName(),
                item.getOrderNum(),
                item.getCreatedAt(),
                item.getUpdatedAt());
    }
}

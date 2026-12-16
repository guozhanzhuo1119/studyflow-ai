package com.studyflow.service;

import com.studyflow.common.ApiException;
import com.studyflow.dto.UploadDtos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

/**
 * 题目/变题正文里的内嵌图片上传。
 *
 * 不落业务表：图片 URL 直接写进 problems.content / variants.content 的 Markdown，
 * 文件存 uploads/images/，由 /uploads/** 静态映射对外提供。
 * 只接受真实图片（按文件头判断，不信任扩展名/Content-Type），避免把 HTML/SVG 当图片上传造成 XSS。
 */
@Service
public class ImageUploadService {

    private static final Logger log = LoggerFactory.getLogger(ImageUploadService.class);
    private static final long MAX_IMAGE_SIZE = 20L * 1024 * 1024;

    private final Path imagesDir;

    public ImageUploadService(@Value("${studyflow.uploads-dir:uploads}") String uploadsDir) {
        this.imagesDir = Paths.get(uploadsDir).toAbsolutePath().normalize().resolve("images");
    }

    public UploadDtos.ImageUploadResponse uploadImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(400, "请选择要上传的图片");
        }
        if (file.getSize() > MAX_IMAGE_SIZE) {
            throw new ApiException(413, "图片不能超过 20MB");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            log.warn("读取上传图片失败", ex);
            throw new ApiException(500, "图片读取失败，请重试");
        }

        String extension = detectExtension(bytes);
        if (extension == null) {
            throw new ApiException(400, "仅支持 PNG / JPG / GIF / WebP / BMP 图片");
        }

        String storedName = "img-" + UUID.randomUUID().toString().replace("-", "") + extension;
        try {
            Files.createDirectories(imagesDir);
            Path target = imagesDir.resolve(storedName).normalize();
            // 防目录穿越：文件名由服务端生成，这里再兜底校验一次
            if (!target.startsWith(imagesDir)) {
                throw new ApiException(400, "非法文件名");
            }
            Files.write(target, bytes,
                    StandardOpenOption.WRITE, StandardOpenOption.CREATE_NEW);
        } catch (IOException ex) {
            log.error("保存图片失败：{}", storedName, ex);
            throw new ApiException(500, "图片保存失败，请重试");
        }

        log.info("图片上传成功：{}，{} KB", storedName, bytes.length / 1024);
        return new UploadDtos.ImageUploadResponse(
                "/uploads/images/" + storedName,
                file.getOriginalFilename(),
                bytes.length);
    }

    /** 按文件头识别格式；识别不了直接拒绝。返回带点的扩展名。 */
    private String detectExtension(byte[] bytes) {
        if (startsWith(bytes, 0, new byte[]{
                (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A})) {
            return ".png";
        }
        if (startsWith(bytes, 0, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF})) {
            return ".jpg";
        }
        if (startsWith(bytes, 0, new byte[]{'G', 'I', 'F', '8', '7', 'a'})
                || startsWith(bytes, 0, new byte[]{'G', 'I', 'F', '8', '9', 'a'})) {
            return ".gif";
        }
        // WEBP：RIFF....WEBP
        if (startsWith(bytes, 0, new byte[]{'R', 'I', 'F', 'F'})
                && startsWith(bytes, 8, new byte[]{'W', 'E', 'B', 'P'})) {
            return ".webp";
        }
        if (startsWith(bytes, 0, new byte[]{'B', 'M'})) {
            return ".bmp";
        }
        return null;
    }

    private boolean startsWith(byte[] bytes, int offset, byte[] signature) {
        if (bytes.length < offset + signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if (bytes[offset + i] != signature[i]) {
                return false;
            }
        }
        return true;
    }
}

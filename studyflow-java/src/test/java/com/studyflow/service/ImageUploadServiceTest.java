package com.studyflow.service;

import com.studyflow.common.ApiException;
import com.studyflow.dto.UploadDtos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImageUploadServiceTest {

    private static final byte[] PNG_SIGNATURE = new byte[]{
            (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x00};

    @TempDir
    Path tempDir;

    @Test
    void savesRealImageAndReturnsPublicUrl() throws Exception {
        ImageUploadService service = new ImageUploadService(tempDir.toString());

        UploadDtos.ImageUploadResponse response = service.uploadImage(
                new MockMultipartFile("file", "题目截图.png", "image/png", PNG_SIGNATURE));

        assertThat(response.url()).startsWith("/uploads/images/img-").endsWith(".png");
        Path saved = tempDir.resolve(response.url().substring("/uploads/".length()));
        assertThat(Files.exists(saved)).isTrue();
        assertThat(Files.readAllBytes(saved)).isEqualTo(PNG_SIGNATURE);
    }

    @Test
    void rejectsHtmlDisguisedAsImage() {
        ImageUploadService service = new ImageUploadService(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile(
                "file", "evil.png", "image/png",
                "<html><script>alert(1)</script></html>".getBytes());

        assertThatThrownBy(() -> service.uploadImage(file))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("仅支持");
    }
}

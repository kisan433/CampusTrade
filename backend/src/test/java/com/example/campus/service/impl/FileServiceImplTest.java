package com.example.campus.service.impl;

import com.example.campus.exception.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 上传内容校验（缺陷 C）。
 * 只校验扩展名不够：把任意文件改名成 .jpg 就能混进来，因此补上文件头与解码两道校验。
 */
class FileServiceImplTest {

    @TempDir
    Path uploadDir;

    private FileServiceImpl service() {
        return new FileServiceImpl(uploadDir.toString(), "jpg,jpeg,png,webp");
    }

    private byte[] imageBytes(String format, int width, int height) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }

    @Test
    @DisplayName("扩展名写 jpg、内容其实是文本时被拒绝")
    void rejectsTextPretendingToBeJpeg() {
        MockMultipartFile file = new MockMultipartFile("file", "evil.jpg", "image/jpeg",
                "这不是图片，只是一段文本".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> service().uploadImage(file))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("文件内容与扩展名不符");
    }

    @Test
    @DisplayName("内容是 GIF、扩展名写 png 时被拒绝")
    void rejectsMismatchedMagic() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "fake.png", "image/png",
                imageBytes("gif", 8, 8));

        assertThatThrownBy(() -> service().uploadImage(file))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("文件内容与扩展名不符");
    }

    @Test
    @DisplayName("真实 PNG 通过校验并落到上传目录")
    void acceptsRealPng() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "cover.png", "image/png",
                imageBytes("png", 24, 24));

        String url = service().uploadImage(file);

        assertThat(url).startsWith("/uploads/").endsWith(".png");
        assertThat(Files.exists(uploadDir.resolve(url.substring("/uploads/".length())))).isTrue();
    }

    @Test
    @DisplayName("真实 JPEG 通过校验")
    void acceptsRealJpeg() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "cover.jpg", "image/jpeg",
                imageBytes("jpg", 24, 24));

        assertThat(service().uploadImage(file)).endsWith(".jpg");
    }

    @Test
    @DisplayName("不在白名单内的扩展名仍然被拦下")
    void rejectsUnsupportedExtension() {
        MockMultipartFile file = new MockMultipartFile("file", "script.sh", "text/plain",
                "#!/bin/sh".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> service().uploadImage(file))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("只支持");
    }
}

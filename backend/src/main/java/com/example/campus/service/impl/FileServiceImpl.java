package com.example.campus.service.impl;

import com.example.campus.exception.BusinessException;
import com.example.campus.service.FileService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class FileServiceImpl implements FileService {

    /** 常见图片格式的魔数（文件头） */
    private static final byte[] JPEG_MAGIC = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_MAGIC = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] RIFF_MAGIC = {'R', 'I', 'F', 'F'};
    private static final byte[] WEBP_MAGIC = {'W', 'E', 'B', 'P'};

    /** 解码后的单边像素上限，避免超大图拖垮内存 */
    private static final int MAX_IMAGE_SIDE = 8_000;

    private final Path uploadDir;
    private final Set<String> allowedExtensions;

    public FileServiceImpl(@Value("${upload.path}") String uploadPath,
                           @Value("${upload.allowed-types}") String allowedTypes) {
        // 转成绝对路径再 normalize：servlet 容器对相对路径的 transferTo 解析基准不一致，
        // 用绝对路径可以避免文件被写到临时目录去。
        this.uploadDir = Paths.get(uploadPath).toAbsolutePath().normalize();
        this.allowedExtensions = Arrays.stream(allowedTypes.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(type -> type.toLowerCase().replaceFirst("^\\.", ""))
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public String uploadImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择要上传的图片");
        }

        String extension = extractExtension(file.getOriginalFilename());
        if (!allowedExtensions.contains(extension)) {
            throw new BusinessException("只支持 " + String.join("/", allowedExtensions) + " 格式的图片");
        }

        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException("图片读取失败，请重试");
        }

        // 只校验扩展名不够：把任意文件改名成 .jpg 也能混进来。
        // 这里再校验文件头（魔数）并真正解码一次，两道都过才允许落地。
        if (!matchesMagic(extension, content)) {
            throw new BusinessException("文件内容与扩展名不符，请上传真实的图片文件");
        }
        verifyDecodable(content);

        // 文件名完全由服务端生成，不使用任何用户输入决定保存路径。
        // 这样即使上传的是伪装成图片的可执行文件，落地后也只是一个无法被解析的 .jpg。
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + extension;

        try {
            Files.createDirectories(uploadDir);
            Path target = uploadDir.resolve(filename).normalize();
            // 兜底防路径穿越：解析后的目标必须仍在上传目录内
            if (!target.startsWith(uploadDir)) {
                throw new BusinessException("非法的文件路径");
            }
            Files.write(target, content);
        } catch (IOException e) {
            throw new BusinessException("图片上传失败，请重试");
        }

        return "/uploads/" + filename;
    }

    /**
     * 按扩展名比对文件头。
     * 未登记签名的类型（比如以后把 gif 加进 upload.allowed-types）返回 true，
     * 交给 verifyDecodable 的解码校验兜底，避免新增配置项就得改这里。
     */
    private boolean matchesMagic(String extension, byte[] content) {
        return switch (extension) {
            case "jpg", "jpeg" -> startsWith(content, JPEG_MAGIC);
            case "png" -> startsWith(content, PNG_MAGIC);
            case "webp" -> isWebp(content);
            default -> true;
        };
    }

    private boolean startsWith(byte[] content, byte[] magic) {
        if (content.length < magic.length) {
            return false;
        }
        for (int i = 0; i < magic.length; i++) {
            if (content[i] != magic[i]) {
                return false;
            }
        }
        return true;
    }

    /** WEBP 的签名是 RIFF....WEBP，中间四个字节是文件长度，需要跳过 */
    private boolean isWebp(byte[] content) {
        if (content.length < 12 || !startsWith(content, RIFF_MAGIC)) {
            return false;
        }
        for (int i = 0; i < WEBP_MAGIC.length; i++) {
            if (content[8 + i] != WEBP_MAGIC[i]) {
                return false;
            }
        }
        return true;
    }

    /**
     * 真正解码一次：能挡掉"合法文件头 + 恶意负载"的 polyglot 文件，
     * 顺便限制尺寸，避免解压炸弹把内存吃满。
     */
    private void verifyDecodable(byte[] content) {
        try (InputStream in = new ByteArrayInputStream(content)) {
            BufferedImage image = ImageIO.read(in);
            if (image == null) {
                throw new BusinessException("图片无法解析，请换一张图片重试");
            }
            if (image.getWidth() > MAX_IMAGE_SIDE || image.getHeight() > MAX_IMAGE_SIDE) {
                throw new BusinessException("图片尺寸过大，单边不能超过 " + MAX_IMAGE_SIDE + " 像素");
            }
        } catch (IOException e) {
            throw new BusinessException("图片无法解析，请换一张图片重试");
        }
    }

    private String extractExtension(String originalFilename) {
        if (!StringUtils.hasText(originalFilename)) {
            throw new BusinessException("无法识别文件名");
        }
        // 只取最后一个点之后的部分，并丢弃可能存在的查询串或路径分隔符
        String name = Paths.get(originalFilename).getFileName().toString();
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            throw new BusinessException("文件缺少扩展名");
        }
        return name.substring(dot + 1).toLowerCase();
    }
}

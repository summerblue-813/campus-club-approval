package com.example.club.service;

import com.example.club.common.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 附件存储：保存到本地目录（默认 backend/uploads），按日期分子目录，
 * 数据库只存相对路径，形如 20261211/uuid.pdf。
 */
@Service
public class AttachmentService {

    private static final long MAX_SIZE = 10L * 1024 * 1024;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "jpg", "jpeg", "png", "webp");
    private static final Pattern RELATIVE_PATH = Pattern.compile(
            "\\d{8}/[0-9a-fA-F-]{36}\\.(pdf|jpg|jpeg|png|webp)");

    private final Path root;

    public AttachmentService(@Value("${app.upload.dir:uploads}") String uploadDir) {
        this.root = Paths.get(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new IllegalStateException("无法创建附件目录: " + root, e);
        }
    }

    public String save(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(400, "请选择要上传的附件");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new ApiException(400, "附件不能超过 10MB");
        }

        String extension = extensionOf(file.getOriginalFilename());
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new ApiException(400, "附件只支持 PDF / JPG / JPEG / PNG / WEBP");
        }

        String dateDir = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String fileName = UUID.randomUUID() + "." + extension;
        Path targetDir = root.resolve(dateDir);
        try {
            Files.createDirectories(targetDir);
            file.transferTo(targetDir.resolve(fileName));
        } catch (IOException e) {
            throw new IllegalStateException("保存附件失败", e);
        }
        return dateDir + "/" + fileName;
    }

    /** 校验附件路径合法且文件存在，返回真实路径 */
    public Path requireValid(String relativePath) {
        if (relativePath == null || !RELATIVE_PATH.matcher(relativePath).matches()) {
            throw new ApiException(400, "附件路径不合法，请重新上传");
        }
        Path path = resolve(relativePath);
        if (!Files.isRegularFile(path)) {
            throw new ApiException(400, "附件不存在或已失效，请重新上传");
        }
        return path;
    }

    public Path resolve(String relativePath) {
        Path path = root.resolve(relativePath).normalize();
        if (!path.startsWith(root)) {
            throw new ApiException(400, "附件路径不合法");
        }
        return path;
    }

    public String contentType(String relativePath) {
        return switch (extensionOf(relativePath)) {
            case "pdf" -> "application/pdf";
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            default -> "application/octet-stream";
        };
    }

    public String extension(String relativePath) {
        return extensionOf(relativePath);
    }

    private String extensionOf(String name) {
        if (name == null) {
            return "";
        }
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return "";
        }
        return name.substring(dot + 1).toLowerCase();
    }
}

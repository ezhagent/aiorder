package com.example.weborder.controller.admin;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.example.weborder.common.Result;
import com.example.weborder.exception.BusinessException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Product image upload; files are stored under the local upload directory. */
@Slf4j
@RestController
@RequestMapping("/api/admin/upload")
@SaCheckRole("ADMIN")
public class AdminUploadController {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "gif", "webp", "svg");

    @Value("${mall.upload-dir}")
    private String uploadDir;

    @PostMapping
    public Result<String> upload(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessException("file is empty");
        }
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        int dot = original.lastIndexOf('.');
        String ext = dot < 0 ? "" : original.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BusinessException("only image files are allowed (jpg, png, gif, webp, svg)");
        }
        try {
            Path dir = Paths.get(uploadDir).toAbsolutePath();
            Files.createDirectories(dir);
            String filename = UUID.randomUUID() + "." + ext;
            file.transferTo(dir.resolve(filename).toFile());
            return Result.success("/upload/" + filename);
        } catch (IOException e) {
            log.error("failed to store uploaded file", e);
            throw new BusinessException(500, "failed to store uploaded file");
        }
    }
}

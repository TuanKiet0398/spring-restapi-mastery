package com.spring.springrestwithai.feature.file;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import com.spring.springrestwithai.config.UploadProperties;
import com.spring.springrestwithai.exception.DuplicateResourceException;
import com.spring.springrestwithai.exception.InvalidRequestException;
import com.spring.springrestwithai.feature.file.dto.FileUploadResponse;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Locale;

@Service
public class FileServiceImpl implements FileService {

    private static final Logger log = LoggerFactory.getLogger(FileServiceImpl.class);
    private static final int MAX_NAME_LENGTH = 100;

    private final UploadProperties uploadProperties;

    public FileServiceImpl(UploadProperties uploadProperties) {
        this.uploadProperties = uploadProperties;
    }

    @Override
    public FileUploadResponse store(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) {
            throw new InvalidRequestException("File không được để trống");
        }

        if (!uploadProperties.allowedFolders().contains(folder)) {
            throw new InvalidRequestException("Folder không hợp lệ, chỉ chấp nhận: " + uploadProperties.allowedFolders());
        }
        String sanitizedName = sanitize(file.getOriginalFilename());
        validateExtension(sanitizedName);
        if (file.getSize() > uploadProperties.maxSize().toBytes()) {
            throw new InvalidRequestException("File vượt quá dung lượng cho phép " + uploadProperties.maxSize().toMegabytes() + "MB");
        }

        String fileName = System.currentTimeMillis() + "_" + sanitizedName;
        Path target = resolveTarget(folder, fileName);
        write(file, target, fileName);
        log.info("Stored upload {}/{} ({} bytes)", folder, fileName, file.getSize());
        return new FileUploadResponse(fileName, folder, "/uploads/" + folder + "/" + fileName,
                file.getSize(), Instant.now());
    }

    /**
     * Keeps only the last path segment, replaces characters outside [A-Za-z0-9._-] with '_',
     * and caps the length while keeping the extension.
     */
    static String sanitize(String originalName) {
        String name = StringUtils.getFilename(originalName == null ? "" : originalName.replace('\\', '/'));
        if (!StringUtils.hasText(name)) {
            throw new InvalidRequestException("Tên file không được để trống");
        }
        String sanitized = name.trim().replaceAll("[^A-Za-z0-9._-]", "_");
        if (sanitized.length() > MAX_NAME_LENGTH) {
            int dot = sanitized.lastIndexOf('.');
            String extension = dot >= 0 ? sanitized.substring(dot) : "";
            sanitized = sanitized.substring(0, MAX_NAME_LENGTH - extension.length()) + extension;
        }
        return sanitized;
    }

    private void validateExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot <= 0 || dot == fileName.length() - 1) {
            throw new InvalidRequestException("Tên file phải có phần tên và đuôi mở rộng");
        }
        String extension = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!uploadProperties.allowedExtensions().contains(extension)) {
            throw new InvalidRequestException("Đuôi file không hợp lệ, chỉ chấp nhận: "
                    + uploadProperties.allowedExtensions());
        }
    }

    private Path resolveTarget(String folder, String fileName) {
        Path base = Path.of(uploadProperties.baseDir()).toAbsolutePath().normalize();
        Path target = base.resolve(folder).resolve(fileName).normalize();
        if (!target.startsWith(base.resolve(folder))) {
            throw new InvalidRequestException("Đường dẫn file không hợp lệ");
        }
        return target;
    }

    private void write(MultipartFile file, Path target, String fileName) {
        try (InputStream input = file.getInputStream()) {
            Files.createDirectories(target.getParent());
            Files.copy(input, target);
        } catch (FileAlreadyExistsException ex) {
            throw new DuplicateResourceException("File", "fileName", fileName);
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not store file " + fileName, ex);
        }
    }
}

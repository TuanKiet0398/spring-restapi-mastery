package com.spring.springrestwithai.feature.file;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;
import com.spring.springrestwithai.config.UploadProperties;
import com.spring.springrestwithai.exception.InvalidRequestException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FileServiceImplTest {
    @TempDir
    Path baseDir;
    FileServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new FileServiceImpl(new UploadProperties(baseDir.toString(), DataSize.ofBytes(10),
                List.of("jpg", "jpeg", "png", "gif", "webp"), List.of("avatars", "logos")));
    }

    @Test
    @DisplayName("stores a valid image under {base}/{folder}/{timestamp}_{name}")
    void store_valid_writesFileAndReturnsUrl() throws Exception {
        var result = service.store(file("photo.PNG", "abc"), "avatars");

        assertTrue(result.fileName().matches("\\d+_photo\\.PNG"));
        assertEquals("/uploads/avatars/" + result.fileName(), result.fileUrl());
        assertEquals(3, result.size());
        assertEquals("abc", Files.readString(baseDir.resolve("avatars").resolve(result.fileName())));
    }

    @Test
    @DisplayName("replaces special characters and strips client-supplied directories")
    void sanitize_specialCharsAndPaths_replacedWithUnderscore() {
        assertEquals("my_photo__2024_.jpg", FileServiceImpl.sanitize("my photo (2024).jpg"));
        assertEquals("passwd.png", FileServiceImpl.sanitize("../../etc/passwd.png"));
        assertEquals("evil.png", FileServiceImpl.sanitize("C:\\Users\\x\\evil.png"));
        assertEquals("_nh.jpg", FileServiceImpl.sanitize("ảnh.jpg"));
    }

    @Test
    @DisplayName("keeps the extension when truncating long names")
    void sanitize_longName_truncatesKeepingExtension() {
        String result = FileServiceImpl.sanitize("a".repeat(300) + ".webp");
        assertEquals(100, result.length());
        assertTrue(result.endsWith(".webp"));
    }

    @Test
    @DisplayName("a traversal attempt in the file name stays inside the folder")
    void store_traversalName_staysInsideFolder() {
        var result = service.store(file("../../outside.png", "x"), "logos");
        assertTrue(Files.exists(baseDir.resolve("logos").resolve(result.fileName())));
        assertFalse(Files.exists(baseDir.getParent().resolve("outside.png")));
    }

    @Test
    @DisplayName("rejects folders outside the whitelist")
    void store_invalidFolder_throws() {
        assertThrows(InvalidRequestException.class, () -> service.store(file("a.png", "x"), "../etc"));
        assertThrows(InvalidRequestException.class, () -> service.store(file("a.png", "x"), "documents"));
    }

    @Test
    @DisplayName("rejects extensions outside the whitelist or missing")
    void store_invalidExtension_throws() {
        for (String name : List.of("shell.jsp", "x.png.exe", "noext", ".png", "trailing.")) {
            assertThrows(InvalidRequestException.class, () -> service.store(file(name, "x"), "avatars"), name);
        }
    }

    @Test
    @DisplayName("rejects empty files, blank names and oversize files")
    void store_emptyBlankOrOversize_throws() {
        assertThrows(InvalidRequestException.class, () -> service.store(file("a.png", ""), "avatars"));
        assertThrows(InvalidRequestException.class, () -> service.store(file("  ", "x"), "avatars"));
        assertThrows(InvalidRequestException.class, () -> service.store(file("a.png", "12345678901"), "avatars"));
        assertThrows(InvalidRequestException.class, () -> service.store(null, "avatars"));
    }

    private MockMultipartFile file(String name, String content) {
        return new MockMultipartFile("file", name, "image/png", content.getBytes());
    }
}

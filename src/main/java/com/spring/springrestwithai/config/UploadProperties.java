package com.spring.springrestwithai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

import java.util.List;

@ConfigurationProperties("app.upload")
public record UploadProperties(
        String baseDir,
        DataSize maxSize,
        List<String> allowedExtensions,
        List<String> allowedFolders) {
}

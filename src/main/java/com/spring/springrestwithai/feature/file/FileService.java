package com.spring.springrestwithai.feature.file;

import org.springframework.web.multipart.MultipartFile;
import com.spring.springrestwithai.feature.file.dto.FileUploadResponse;

public interface FileService {

    FileUploadResponse store(MultipartFile file, String folder);
}

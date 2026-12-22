package com.spring.springrestwithai.feature.file;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import com.spring.springrestwithai.config.JwtConfig;
import com.spring.springrestwithai.config.SecurityConfig;
import com.spring.springrestwithai.feature.permission.PermissionRepository;
import com.spring.springrestwithai.security.PermissionAuthorizationManager;
import com.spring.springrestwithai.exception.GlobalExceptionHandler;
import com.spring.springrestwithai.exception.InvalidRequestException;
import com.spring.springrestwithai.feature.file.dto.FileUploadResponse;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FileController.class)
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class, PermissionAuthorizationManager.class})
@WithMockUser
class FileControllerTest {
    private static final MockMultipartFile FILE =
            new MockMultipartFile("file", "avatar.jpg", "image/jpeg", "img".getBytes());

    @Autowired
    MockMvc mvc;
    @MockitoBean
    PermissionRepository permissionRepository;
    @MockitoBean
    FileService service;

    @Test
    @WithAnonymousUser
    void upload_noToken_returns401() throws Exception {
        mvc.perform(multipart("/api/v1/files").file(FILE).param("folder", "avatars"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.statusCode").value(401));
    }

    @Test
    void upload_valid_returns201() throws Exception {
        when(service.store(any(), eq("avatars"))).thenReturn(new FileUploadResponse("1_avatar.jpg", "avatars",
                "/uploads/avatars/1_avatar.jpg", 3, Instant.now()));
        mvc.perform(multipart("/api/v1/files").file(FILE).param("folder", "avatars"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statusCode").value(201))
                .andExpect(jsonPath("$.data.fileUrl").value("/uploads/avatars/1_avatar.jpg"));
    }

    @Test
    void upload_rejectedByService_returns400() throws Exception {
        when(service.store(any(), any())).thenThrow(new InvalidRequestException("Folder không hợp lệ"));
        mvc.perform(multipart("/api/v1/files").file(FILE).param("folder", "documents"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.statusCode").value(400));
    }

    @Test
    void upload_missingFile_returns400() throws Exception {
        mvc.perform(multipart("/api/v1/files").param("folder", "avatars"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.statusCode").value(400));
    }

    @Test
    void upload_missingFolder_returns400() throws Exception {
        mvc.perform(multipart("/api/v1/files").file(FILE))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.statusCode").value(400));
    }
}

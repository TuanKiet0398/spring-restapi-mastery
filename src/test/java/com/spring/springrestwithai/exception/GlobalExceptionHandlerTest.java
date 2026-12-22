package com.spring.springrestwithai.exception;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import com.spring.springrestwithai.config.JwtConfig;
import com.spring.springrestwithai.config.SecurityConfig;
import com.spring.springrestwithai.feature.permission.PermissionRepository;
import com.spring.springrestwithai.security.PermissionAuthorizationManager;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = GlobalExceptionHandlerTest.ThrowingController.class)
@Import({GlobalExceptionHandlerTest.ThrowingController.class, SecurityConfig.class, JwtConfig.class,
        GlobalExceptionHandler.class, PermissionAuthorizationManager.class})
class GlobalExceptionHandlerTest {

    @Autowired
    MockMvc mvc;
    @MockitoBean
    PermissionRepository permissionRepository;

    @RestController
    static class ThrowingController {

        @GetMapping("/test/not-found")
        void notFound() {
            throw new ResourceNotFoundException("User", "id", 99);
        }

        @GetMapping("/test/duplicate")
        void duplicate() {
            throw new DuplicateResourceException("User", "email", "a@b.c");
        }

        @GetMapping("/test/invalid")
        void invalid() {
            throw new InvalidRequestException("bad input");
        }

        @GetMapping("/test/app")
        void app() {
            throw new AppException("locked", HttpStatus.LOCKED);
        }

        @GetMapping("/test/unexpected")
        void unexpected() {
            throw new IllegalStateException("boom");
        }
    }

    @Test
    @WithMockUser
    void resourceNotFound_returns404() throws Exception {
        mvc.perform(get("/test/not-found")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.statusCode").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @WithMockUser
    void duplicateResource_returns409() throws Exception {
        mvc.perform(get("/test/duplicate")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.statusCode").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @WithMockUser
    void invalidRequest_returns400() throws Exception {
        mvc.perform(get("/test/invalid")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.statusCode").value(400))
                .andExpect(jsonPath("$.message").value("bad input"))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @WithMockUser
    void appException_usesItsOwnStatus() throws Exception {
        mvc.perform(get("/test/app")).andExpect(status().isLocked())
                .andExpect(jsonPath("$.statusCode").value(423))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @WithMockUser
    void unexpectedException_returns500WithoutLeakingMessage() throws Exception {
        mvc.perform(get("/test/unexpected")).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.statusCode").value(500))
                .andExpect(jsonPath("$.message").value("Đã xảy ra lỗi hệ thống, vui lòng thử lại sau"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @WithMockUser
    void unmappedPath_returns404() throws Exception {
        mvc.perform(get("/api/v1/does-not-exist")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.statusCode").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.timestamp").exists());
    }
}

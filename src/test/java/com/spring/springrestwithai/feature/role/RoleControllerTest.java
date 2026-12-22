package com.spring.springrestwithai.feature.role;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import com.spring.springrestwithai.config.JwtConfig;
import com.spring.springrestwithai.config.SecurityConfig;
import com.spring.springrestwithai.dto.PageResponse;
import com.spring.springrestwithai.exception.DuplicateResourceException;
import com.spring.springrestwithai.exception.GlobalExceptionHandler;
import com.spring.springrestwithai.feature.permission.PermissionRepository;
import com.spring.springrestwithai.feature.role.dto.RoleResponse;
import com.spring.springrestwithai.security.PermissionAuthorizationManager;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RoleController.class)
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class, PermissionAuthorizationManager.class})
class RoleControllerTest {
    @Autowired
    MockMvc mvc;
    @MockitoBean
    PermissionRepository permissionRepository;
    @MockitoBean
    RoleService service;

    @Test
    @WithMockUser
    @DisplayName("list returns a page with meta and result")
    void getList_authenticated_returnsPage() throws Exception {
        RoleResponse role = new RoleResponse(1L, "ADMIN", null,
                List.of(new RoleResponse.PermissionResponse(1L, "VIEW_USERS", "/api/v1/users", "GET", "USER")),
                null, null);
        when(service.getAll(any())).thenReturn(new PageResponse<>(new PageResponse.Meta(1, 10, 1, 1), List.of(role)));
        mvc.perform(get("/api/v1/roles")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.meta.total").value(1))
                .andExpect(jsonPath("$.data.result[0].name").value("ADMIN"))
                .andExpect(jsonPath("$.data.result[0].permissions[0].name").value("VIEW_USERS"));
    }

    @Test
    @WithMockUser
    @DisplayName("sorting on a field outside the whitelist returns 400")
    void getList_unknownSortField_returns400() throws Exception {
        mvc.perform(get("/api/v1/roles").param("sort", "permissions,asc"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.statusCode").value(400));
    }

    @Test
    @WithMockUser
    @DisplayName("creating a role with an existing name returns 409")
    void create_duplicateName_returns409() throws Exception {
        when(service.create(any())).thenThrow(new DuplicateResourceException("Role", "name", "HR"));
        mvc.perform(post("/api/v1/roles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"HR\",\"permissionIds\":[]}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.statusCode").value(409));
    }
}

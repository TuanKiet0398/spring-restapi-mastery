package com.spring.springrestwithai.feature.user;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import com.spring.springrestwithai.config.JwtConfig;
import com.spring.springrestwithai.config.SecurityConfig;
import com.spring.springrestwithai.dto.PageResponse;
import com.spring.springrestwithai.feature.permission.PermissionRepository;
import com.spring.springrestwithai.security.PermissionAuthorizationManager;
import com.spring.springrestwithai.exception.DuplicateResourceException;
import com.spring.springrestwithai.exception.GlobalExceptionHandler;
import com.spring.springrestwithai.exception.ResourceNotFoundException;
import com.spring.springrestwithai.feature.user.User.GenderEnum;
import com.spring.springrestwithai.feature.user.dto.UserResponse;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class, PermissionAuthorizationManager.class})
class UserControllerTest {
    private static final String CREATE_BODY = """
            {"name":"Tran Thi B","email":"tran@example.com","password":"password123","age":30,
             "gender":"FEMALE","address":"Ha Noi","avatar":"1700000000000_avatar.png","companyId":1,"roleIds":[3]}""";
    private static final String UPDATE_BODY = """
            {"id":2,"name":"Tran Thi B","age":31,"gender":"FEMALE","address":"Da Nang",
             "avatar":"1700000000000_avatar.png","companyId":1,"roleIds":[3]}""";

    @Autowired
    MockMvc mvc;
    @MockitoBean
    PermissionRepository permissionRepository;
    @MockitoBean
    UserService service;

    @Test
    void getList_unauthorized_returns401() throws Exception {
        mvc.perform(get("/api/v1/users")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser
    void getList_authenticated_returnsUsersWithoutPassword() throws Exception {
        when(service.getAll(any())).thenReturn(new PageResponse<>(new PageResponse.Meta(1, 10, 1, 1), List.of(response())));
        mvc.perform(get("/api/v1/users")).andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode").value(200))
                .andExpect(jsonPath("$.data.meta.page").value(1))
                .andExpect(jsonPath("$.data.meta.total").value(1))
                .andExpect(jsonPath("$.data.result[0].company.name").value("HoiDanIT"))
                .andExpect(jsonPath("$.data.result[0].roles[0].name").value("HR"))
                .andExpect(jsonPath("$.data.result[0].password").doesNotExist());
        verify(service).getAll(PageRequest.of(0, 10, Sort.by("id")));
    }

    @Test
    @WithMockUser
    @DisplayName("page, size and sort query params become a 0-based Pageable with an id tie-breaker")
    void getList_queryParams_forwardsPageable() throws Exception {
        when(service.getAll(any())).thenReturn(new PageResponse<>(new PageResponse.Meta(2, 5, 0, 0), List.of()));
        mvc.perform(get("/api/v1/users").param("page", "2").param("size", "5").param("sort", "name,desc"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.meta.page").value(2));
        verify(service).getAll(PageRequest.of(1, 5, Sort.by(Sort.Direction.DESC, "name").and(Sort.by("id"))));
    }

    @Test
    @WithMockUser
    @DisplayName("sorting on a field outside the whitelist returns 400")
    void getList_unknownSortField_returns400() throws Exception {
        mvc.perform(get("/api/v1/users").param("sort", "password,asc"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.statusCode").value(400));
        verifyNoInteractions(service);
    }

    @Test
    @WithMockUser
    @DisplayName("page below 1, size above 100 or a bad direction returns 400")
    void getList_outOfRangeParams_returns400() throws Exception {
        mvc.perform(get("/api/v1/users").param("page", "0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/users").param("size", "101")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/users").param("sort", "name,up")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    @WithMockUser
    void getById_missing_returns404() throws Exception {
        when(service.getById(99L)).thenThrow(new ResourceNotFoundException("User", "id", 99));
        mvc.perform(get("/api/v1/users/99")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.statusCode").value(404));
    }

    @Test
    @WithMockUser
    void create_valid_returns201() throws Exception {
        when(service.create(any())).thenReturn(response());
        mvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.statusCode").value(201))
                .andExpect(jsonPath("$.data.id").value(2));
    }

    @Test
    @WithMockUser
    void create_invalid_returns400() throws Exception {
        mvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"email\":\"bad\",\"password\":\"1\",\"roleIds\":[]}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.statusCode").value(400));
    }

    @Test
    @WithMockUser
    @DisplayName("create rejects a password shorter than 8 characters")
    void create_shortPassword_returns400() throws Exception {
        mvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE_BODY.replace("password123", "pass123")))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser
    @DisplayName("create rejects an avatar that is not a plain stored file name")
    void create_avatarWithPath_returns400() throws Exception {
        mvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE_BODY.replace("1700000000000_avatar.png", "../secret/a.png")))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser
    void create_duplicateEmail_returns409() throws Exception {
        when(service.create(any())).thenThrow(new DuplicateResourceException("User", "email", "tran@example.com"));
        mvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.statusCode").value(409));
    }

    @Test
    @WithMockUser
    void update_valid_returns200() throws Exception {
        when(service.update(any())).thenReturn(response());
        mvc.perform(put("/api/v1/users").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statusCode").value(200));
    }

    @Test
    @WithMockUser
    void update_shortPassword_returns400() throws Exception {
        mvc.perform(put("/api/v1/users").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":2,\"name\":\"Tran\",\"password\":\"1234567\",\"roleIds\":[]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser
    void update_missing_returns404() throws Exception {
        when(service.update(any())).thenThrow(new ResourceNotFoundException("User", "id", 2));
        mvc.perform(put("/api/v1/users").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.statusCode").value(404));
    }

    @Test
    @WithMockUser
    void delete_existing_returns200() throws Exception {
        mvc.perform(delete("/api/v1/users/2")).andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode").value(200));
    }

    @Test
    @WithMockUser
    void create_duplicateRaceCaughtByDatabase_returns409() throws Exception {
        when(service.create(any())).thenThrow(new DataIntegrityViolationException("Duplicate entry for key 'email'"));
        mvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.statusCode").value(409));
    }

    @Test
    @WithMockUser
    void update_concurrentModification_returns409() throws Exception {
        when(service.update(any())).thenThrow(new ObjectOptimisticLockingFailureException(User.class, 2L));
        mvc.perform(put("/api/v1/users").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.statusCode").value(409));
    }

    private UserResponse response() {
        return new UserResponse(2L, "Tran Thi B", "tran@example.com", 30, GenderEnum.FEMALE, "Ha Noi", null,
                new UserResponse.CompanyInfo(1L, "HoiDanIT"), List.of(new UserResponse.RoleInfo(3L, "HR")),
                null, null);
    }
}

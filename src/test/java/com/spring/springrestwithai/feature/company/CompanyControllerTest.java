package com.spring.springrestwithai.feature.company;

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
import com.spring.springrestwithai.feature.permission.PermissionRepository;
import com.spring.springrestwithai.security.PermissionAuthorizationManager;
import com.spring.springrestwithai.exception.GlobalExceptionHandler;
import com.spring.springrestwithai.exception.ResourceNotFoundException;
import com.spring.springrestwithai.feature.company.dto.CompanyResponse;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CompanyController.class)
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class, PermissionAuthorizationManager.class})
class CompanyControllerTest {
    @Autowired
    MockMvc mvc;
    @MockitoBean
    PermissionRepository permissionRepository;
    @MockitoBean
    CompanyService service;

    @Test
    void getList_unauthorized_returns401() throws Exception {
        mvc.perform(get("/api/v1/companies")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser
    void getList_authenticated_returnsWrappedList() throws Exception {
        when(service.getAll(any())).thenReturn(new PageResponse<>(new PageResponse.Meta(1, 10, 1, 1), List.of(response(1L))));
        mvc.perform(get("/api/v1/companies")).andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode").value(200))
                .andExpect(jsonPath("$.data.meta.total").value(1))
                .andExpect(jsonPath("$.data.result[0].name").value("HoiDanIT"));
    }

    @Test
    @WithMockUser
    @DisplayName("sorting on a field outside the whitelist returns 400")
    void getList_unknownSortField_returns400() throws Exception {
        mvc.perform(get("/api/v1/companies").param("sort", "description,asc"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.statusCode").value(400));
    }

    @Test
    @WithMockUser
    void getById_missing_returns404() throws Exception {
        when(service.getById(99L)).thenThrow(new ResourceNotFoundException("Company", "id", 99));
        mvc.perform(get("/api/v1/companies/99")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.statusCode").value(404));
    }

    @Test
    @WithMockUser
    void create_valid_returns201() throws Exception {
        when(service.create(any())).thenReturn(response(1L));
        mvc.perform(post("/api/v1/companies").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"HoiDanIT\",\"description\":\"Education\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.statusCode").value(201))
                .andExpect(jsonPath("$.data.id").value(1));
    }

    @Test
    @WithMockUser
    void create_blankName_returns400() throws Exception {
        mvc.perform(post("/api/v1/companies").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.statusCode").value(400));
    }

    @Test
    @WithMockUser
    void update_valid_returns200() throws Exception {
        when(service.update(any())).thenReturn(response(1L));
        mvc.perform(put("/api/v1/companies").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":1,\"name\":\"HoiDanIT\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statusCode").value(200));
    }

    @Test
    @WithMockUser
    void update_missing_returns404() throws Exception {
        when(service.update(any())).thenThrow(new ResourceNotFoundException("Company", "id", 99));
        mvc.perform(put("/api/v1/companies").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":99,\"name\":\"HoiDanIT\"}"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.statusCode").value(404));
    }

    @Test
    @WithMockUser
    void delete_existing_returns200() throws Exception {
        mvc.perform(delete("/api/v1/companies/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode").value(200));
    }

    private CompanyResponse response(Long id) {
        return new CompanyResponse(id, "HoiDanIT", "Education", "HCMC", "/logo.png", null, null);
    }
}

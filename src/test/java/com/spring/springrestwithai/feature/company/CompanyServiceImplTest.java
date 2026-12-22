package com.spring.springrestwithai.feature.company;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import com.spring.springrestwithai.dto.PageResponse;
import com.spring.springrestwithai.exception.ResourceNotFoundException;
import com.spring.springrestwithai.feature.company.dto.CreateCompanyRequest;
import com.spring.springrestwithai.feature.company.dto.UpdateCompanyRequest;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CompanyServiceImplTest {
    @Mock
    CompanyRepository repository;
    @InjectMocks
    CompanyServiceImpl service;

    @Test
    @DisplayName("creates a company")
    void create_valid_savesCompany() {
        when(repository.save(any(Company.class))).thenAnswer(call -> call.getArgument(0));
        var result = service.create(new CreateCompanyRequest("HoiDanIT", "Education", "HCMC", "/logo.png"));
        assertEquals("HoiDanIT", result.name());
        assertEquals("Education", result.description());
        verify(repository).save(any(Company.class));
    }

    @Test
    @DisplayName("gets a company by id")
    void getById_found_returnsCompany() {
        when(repository.findById(1L)).thenReturn(Optional.of(company(1L)));
        assertEquals("HoiDanIT", service.getById(1L).name());
    }

    @Test
    @DisplayName("throws when company id does not exist")
    void getById_missing_throwsNotFound() {
        when(repository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getById(1L));
    }

    @Test
    @DisplayName("returns one page of companies with 1-based meta")
    void getAll_page_returnsMappedPageWithMeta() {
        Pageable pageable = PageRequest.of(0, 10);
        when(repository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(company(1L)), pageable, 11));

        var result = service.getAll(pageable);

        assertEquals(1, result.result().size());
        assertEquals(new PageResponse.Meta(1, 10, 2, 11), result.meta());
    }

    @Test
    @DisplayName("updates an existing company")
    void update_found_updatesCompany() {
        when(repository.findById(1L)).thenReturn(Optional.of(company(1L)));
        when(repository.save(any(Company.class))).thenAnswer(call -> call.getArgument(0));
        var result = service.update(new UpdateCompanyRequest(1L, "Updated", "Tech", "Da Nang", "/new.png"));
        assertEquals("Updated", result.name());
        assertEquals("Tech", result.description());
    }

    @Test
    @DisplayName("throws when updating a missing company")
    void update_missing_throwsNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.update(
                new UpdateCompanyRequest(99L, "Updated", null, null, null)));
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("deletes an existing company")
    void delete_found_deletesCompany() {
        Company company = company(1L);
        when(repository.findById(1L)).thenReturn(Optional.of(company));
        service.delete(1L);
        verify(repository).delete(company);
    }

    @Test
    @DisplayName("throws when deleting a missing company")
    void delete_missing_throwsNotFound() {
        when(repository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.delete(1L));
    }

    private Company company(Long id) {
        Company company = new Company();
        company.setId(id);
        company.setName("HoiDanIT");
        company.setDescription("Education");
        return company;
    }
}

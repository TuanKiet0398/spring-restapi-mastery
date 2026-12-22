package com.spring.springrestwithai.feature.company;

import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.spring.springrestwithai.dto.ApiResponse;
import com.spring.springrestwithai.dto.PageResponse;
import com.spring.springrestwithai.feature.company.dto.CompanyResponse;
import com.spring.springrestwithai.feature.company.dto.CreateCompanyRequest;
import com.spring.springrestwithai.feature.company.dto.UpdateCompanyRequest;

import java.net.URI;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/companies")
public class CompanyController {
    private static final Set<String> SORTABLE_FIELDS = Set.of("id", "name", "address", "createdAt", "updatedAt");

    private final CompanyService companyService;

    public CompanyController(CompanyService companyService) {
        this.companyService = companyService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<CompanyResponse>>> getAll(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id,asc") String sort) {
        Pageable pageable = PageResponse.toPageable(page, size, sort, SORTABLE_FIELDS);
        return ResponseEntity.ok(ApiResponse.success("Fetch all companies", companyService.getAll(pageable)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CompanyResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Fetch company", companyService.getById(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CompanyResponse>> create(@Valid @RequestBody CreateCompanyRequest request) {
        CompanyResponse created = companyService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/companies/" + created.id()))
                .body(ApiResponse.created("Company created", created));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<CompanyResponse>> update(@Valid @RequestBody UpdateCompanyRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Company updated", companyService.update(request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        companyService.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Company deleted", null));
    }
}

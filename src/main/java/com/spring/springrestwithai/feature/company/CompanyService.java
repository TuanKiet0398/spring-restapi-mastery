package com.spring.springrestwithai.feature.company;

import org.springframework.data.domain.Pageable;
import com.spring.springrestwithai.dto.PageResponse;
import com.spring.springrestwithai.feature.company.dto.CompanyResponse;
import com.spring.springrestwithai.feature.company.dto.CreateCompanyRequest;
import com.spring.springrestwithai.feature.company.dto.UpdateCompanyRequest;

public interface CompanyService {
    PageResponse<CompanyResponse> getAll(Pageable pageable);

    CompanyResponse getById(Long id);

    CompanyResponse create(CreateCompanyRequest request);

    CompanyResponse update(UpdateCompanyRequest request);

    void delete(Long id);
}

package com.spring.springrestwithai.feature.company;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.spring.springrestwithai.dto.PageResponse;
import com.spring.springrestwithai.exception.ResourceNotFoundException;
import com.spring.springrestwithai.feature.company.dto.CompanyResponse;
import com.spring.springrestwithai.feature.company.dto.CreateCompanyRequest;
import com.spring.springrestwithai.feature.company.dto.UpdateCompanyRequest;

@Service
@Transactional(readOnly = true)
public class CompanyServiceImpl implements CompanyService {
    private final CompanyRepository companyRepository;

    public CompanyServiceImpl(CompanyRepository companyRepository) {
        this.companyRepository = companyRepository;
    }

    @Override
    public PageResponse<CompanyResponse> getAll(Pageable pageable) {
        return PageResponse.of(companyRepository.findAll(pageable).map(CompanyResponse::fromEntity));
    }

    @Override
    public CompanyResponse getById(Long id) {
        return CompanyResponse.fromEntity(findById(id));
    }

    @Override
    @Transactional
    public CompanyResponse create(CreateCompanyRequest request) {
        Company company = new Company();
        apply(company, request.name(), request.description(), request.address(), request.logo());
        return CompanyResponse.fromEntity(companyRepository.save(company));
    }

    @Override
    @Transactional
    public CompanyResponse update(UpdateCompanyRequest request) {
        Company company = findById(request.id());
        apply(company, request.name(), request.description(), request.address(), request.logo());
        return CompanyResponse.fromEntity(companyRepository.save(company));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        companyRepository.delete(findById(id));
    }

    private Company findById(Long id) {
        return companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", id));
    }

    private void apply(Company company, String name, String description, String address, String logo) {
        company.setName(name);
        company.setDescription(description);
        company.setAddress(address);
        company.setLogo(logo);
    }
}

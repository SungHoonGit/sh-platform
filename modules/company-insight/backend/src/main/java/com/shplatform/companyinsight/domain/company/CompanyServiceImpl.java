package com.shplatform.companyinsight.domain.company;

import com.shplatform.common.exception.BusinessException;
import com.shplatform.common.exception.ErrorCode;
import com.shplatform.companyinsight.infrastructure.company.CompanyEntity;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CompanyServiceImpl implements CompanyService {

    private final CompanyRepository companyRepository;

    public CompanyServiceImpl(CompanyRepository companyRepository) {
        this.companyRepository = companyRepository;
    }

    @Override
    public List<CompanySummary> search(String q, int limit) {
        String keyword = q == null ? "" : q.trim();
        int size = Math.max(1, Math.min(limit, 50));
        if (keyword.isEmpty()) {
            return List.of();
        }
        return companyRepository.findByDisplayNameContainingIgnoreCaseOrderByDisplayNameAsc(keyword, PageRequest.of(0, size))
                .stream()
                .map(this::toSummary)
                .toList();
    }

    @Override
    public CompanyDetail get(Long id) {
        CompanyEntity e = companyRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Company not found: " + id));
        return toDetail(e);
    }

    @Override
    public List<CompanyMapPoint> mapPoints(double swLat, double swLng, double neLat, double neLng, int limit) {
        int size = Math.max(1, Math.min(limit, 500));
        return companyRepository.findMapPoints(swLat, swLng, neLat, neLng, size).stream()
                .map(r -> new CompanyMapPoint(
                        ((Number) r[0]).longValue(),
                        (String) r[1],
                        ((Number) r[2]).doubleValue(),
                        ((Number) r[3]).doubleValue(),
                        (String) r[4]))
                .toList();
    }

    private CompanySummary toSummary(CompanyEntity e) {
        return new CompanySummary(e.getId(), e.getDisplayName(), e.getBizNo(), e.getCompanyStatus(), e.getIndustryName());
    }

    private CompanyDetail toDetail(CompanyEntity e) {
        return new CompanyDetail(e.getId(), e.getDisplayName(), e.getBizNo(), e.getCorpRegNo(), e.getDartCorpCode(),
                e.getRepresentativeName(), e.getCompanyStatus(),
                e.getFoundedDate() == null ? null : e.getFoundedDate().toString(),
                e.getEmployeeCount(), e.getIndustryName());
    }
}

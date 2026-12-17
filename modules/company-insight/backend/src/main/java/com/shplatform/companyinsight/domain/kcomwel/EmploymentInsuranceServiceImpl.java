package com.shplatform.companyinsight.domain.kcomwel;

import com.shplatform.companyinsight.infrastructure.company.CompanyEntity;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import com.shplatform.companyinsight.infrastructure.kcomwel.EmploymentInsuranceEntity;
import com.shplatform.companyinsight.infrastructure.kcomwel.EmploymentInsuranceRepository;
import com.shplatform.companyinsight.infrastructure.kcomwel.KcomwelInsuranceClient;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
public class EmploymentInsuranceServiceImpl implements EmploymentInsuranceService {

    private static final Logger log = LoggerFactory.getLogger(EmploymentInsuranceServiceImpl.class);
    private static final List<String> INSURANCE_TYPES = List.of("1", "2");

    private final CompanyRepository companyRepository;
    private final EmploymentInsuranceRepository insuranceRepository;
    private final KcomwelInsuranceClient client;

    public EmploymentInsuranceServiceImpl(CompanyRepository companyRepository,
                                          EmploymentInsuranceRepository insuranceRepository,
                                          KcomwelInsuranceClient client) {
        this.companyRepository = companyRepository;
        this.insuranceRepository = insuranceRepository;
        this.client = client;
    }

    @Override
    public SyncResult sync(int limit) {
        int size = Math.max(1, Math.min(limit, 200));
        List<CompanyEntity> companies = companyRepository.findByBizNoIsNotNullOrderByIdAsc(PageRequest.of(0, size));
        int rows = 0;
        int unmatched = 0;
        int failed = 0;
        for (CompanyEntity company : companies) {
            String bizNo = digits(company.getBizNo());
            if (bizNo.length() != 10) {
                unmatched++;
                continue;
            }
            boolean any = false;
            for (String type : INSURANCE_TYPES) {
                try {
                    List<KcomwelInsuranceClient.StatusItem> items = client.fetch(bizNo, type);
                    for (KcomwelInsuranceClient.StatusItem item : items) {
                        upsert(company.getId(), bizNo, item);
                        rows++;
                        any = true;
                    }
                } catch (RuntimeException ex) {
                    failed++;
                    log.warn("KCOMWEL sync failed companyId={} type={}: {}", company.getId(), type, ex.toString());
                }
            }
            if (!any) unmatched++;
        }
        log.info("KCOMWEL sync done companies={} rows={} unmatched={} failed={}",
                companies.size(), rows, unmatched, failed);
        return new SyncResult(companies.size(), rows, unmatched, failed);
    }

    private void upsert(Long companyId, String bizNo, KcomwelInsuranceClient.StatusItem item) {
        String type = item.insuranceType().isEmpty() ? "" : item.insuranceType();
        if (type.isEmpty()) return;
        EmploymentInsuranceEntity entity = insuranceRepository
                .findByCompanyIdAndInsuranceType(companyId, type)
                .orElseGet(() -> {
                    EmploymentInsuranceEntity n = new EmploymentInsuranceEntity();
                    n.setCompanyId(companyId);
                    n.setInsuranceType(type);
                    return n;
                });
        entity.setBizNo(item.bizNo().isEmpty() ? bizNo : digits(item.bizNo()));
        entity.setWorkplaceName(blankToNull(item.workplaceName()));
        entity.setPermanentCount(parseInt(item.permanentCount()));
        entity.setAddressText(blankToNull(item.address()));
        entity.setPostalCode(blankToNull(item.postalCode()));
        entity.setEstablishedDate(blankToNull(item.establishedDate()));
        entity.setEmploymentIndustryCd(blankToNull(item.employmentIndustryCd()));
        entity.setEmploymentIndustryNm(blankToNull(item.employmentIndustryName()));
        entity.setAccidentIndustryCd(blankToNull(item.accidentIndustryCd()));
        entity.setAccidentIndustryNm(blankToNull(item.accidentIndustryName()));
        entity.setJoinType(blankToNull(item.joinType()));
        entity.setCollectedAt(LocalDateTime.now());
        insuranceRepository.save(entity);
    }

    private Integer parseInt(String value) {
        String d = digits(value);
        if (d.isEmpty() || d.length() > 9) return null;
        try {
            return Integer.parseInt(d);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String digits(String value) {
        return value == null ? "" : value.replaceAll("[^0-9]", "");
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

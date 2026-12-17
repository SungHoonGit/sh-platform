package com.shplatform.companyinsight.domain.profile;

import com.shplatform.companyinsight.infrastructure.company.CompanyEntity;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import com.shplatform.companyinsight.infrastructure.fsc.FscCorpBasicClient;
import com.shplatform.companyinsight.infrastructure.snapshot.SourceSnapshotWriter;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
public class CompanyProfileServiceImpl implements CompanyProfileService {

    private static final Logger log = LoggerFactory.getLogger(CompanyProfileServiceImpl.class);
    private static final String SOURCE = "FSC_CORP_BASIC";
    private static final DateTimeFormatter YYYYMMDD = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final CompanyRepository companyRepository;
    private final FscCorpBasicClient client;
    private final SourceSnapshotWriter snapshotWriter;

    public CompanyProfileServiceImpl(CompanyRepository companyRepository,
                                     FscCorpBasicClient client,
                                     SourceSnapshotWriter snapshotWriter) {
        this.companyRepository = companyRepository;
        this.client = client;
        this.snapshotWriter = snapshotWriter;
    }

    @Override
    public SyncResult syncProfiles(int limit) {
        int size = Math.max(1, Math.min(limit, 200));
        List<CompanyEntity> companies = companyRepository.findProfileCandidates(PageRequest.of(0, size));
        int requested = companies.size();
        int matched = 0;
        int unmatched = 0;
        int failed = 0;
        for (CompanyEntity company : companies) {
            String crno = digits(company.getCorpRegNo());
            String bizNo = digits(company.getBizNo());
            try {
                List<FscCorpBasicClient.OutlineRow> rows = client.fetchOutline(
                        crno.isEmpty() ? null : crno, crno.isEmpty() ? company.getDisplayName() : null);
                FscCorpBasicClient.OutlineRow match = pick(rows, bizNo, company.getDisplayName());
                if (match == null) {
                    snapshotWriter.save(company.getId(), SOURCE, snapshotKey(company, crno, bizNo), "{}");
                    unmatched++;
                    continue;
                }
                apply(company, match);
                companyRepository.save(company);
                snapshotWriter.save(company.getId(), SOURCE, snapshotKey(company, crno, bizNo), match.rawJson());
                matched++;
            } catch (RuntimeException ex) {
                failed++;
                log.warn("FSC corp basic sync failed companyId={}: {}", company.getId(), ex.toString());
            }
        }
        log.info("FSC corp basic sync done requested={} matched={} unmatched={} failed={}",
                requested, matched, unmatched, failed);
        return new SyncResult(requested, matched, unmatched, failed);
    }

    private FscCorpBasicClient.OutlineRow pick(List<FscCorpBasicClient.OutlineRow> rows, String bizNo, String displayName) {
        if (rows == null || rows.isEmpty()) return null;
        if (!bizNo.isEmpty()) {
            for (FscCorpBasicClient.OutlineRow row : rows) {
                if (bizNo.equals(digits(row.bizNo()))) return row;
            }
            return null;
        }
        if (rows.size() == 1) return rows.get(0);
        String target = normalizeName(displayName);
        for (FscCorpBasicClient.OutlineRow row : rows) {
            if (target.equals(normalizeName(row.corpNm()))) return row;
        }
        return null;
    }

    private void apply(CompanyEntity company, FscCorpBasicClient.OutlineRow row) {
        if (isBlank(company.getRepresentativeName()) && !isBlank(row.representativeName())) {
            company.setRepresentativeName(row.representativeName());
        }
        if (company.getFoundedDate() == null) {
            company.setFoundedDate(parseDate(row.establishedDate()));
        }
        if (isBlank(company.getCorpRegNo()) && digits(row.crno()).length() == 13) {
            company.setCorpRegNo(digits(row.crno()));
        }
        if (isBlank(company.getBizNo()) && digits(row.bizNo()).length() == 10) {
            company.setBizNo(digits(row.bizNo()));
        }
        if (isBlank(company.getIndustryName())) {
            String industry = !isBlank(row.industryName()) ? row.industryName() : row.mainBusiness();
            if (!isBlank(industry)) company.setIndustryName(industry);
        }
        if (company.getEmployeeCount() == null) {
            Integer count = parseInt(row.employeeCount());
            if (count != null && count > 0) company.setEmployeeCount(count);
        }
        company.setSourceUpdatedAt(LocalDateTime.now());
    }

    private String snapshotKey(CompanyEntity company, String crno, String bizNo) {
        if (!crno.isEmpty()) return crno;
        if (!bizNo.isEmpty()) return bizNo;
        return "company-" + company.getId();
    }

    private LocalDate parseDate(String value) {
        String d = digits(value);
        if (d.length() != 8) return null;
        try {
            return LocalDate.parse(d, YYYYMMDD);
        } catch (RuntimeException ex) {
            return null;
        }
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

    private String normalizeName(String value) {
        return value == null ? "" : value.replaceAll("\\s+", "").toLowerCase();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}

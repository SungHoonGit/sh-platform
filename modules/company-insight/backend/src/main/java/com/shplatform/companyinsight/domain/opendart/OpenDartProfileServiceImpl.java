package com.shplatform.companyinsight.domain.opendart;

import com.shplatform.companyinsight.infrastructure.company.CompanyEntity;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import com.shplatform.companyinsight.infrastructure.opendart.OpenDartClient;
import com.shplatform.companyinsight.infrastructure.snapshot.SourceSnapshotWriter;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
public class OpenDartProfileServiceImpl implements OpenDartProfileService {

    private static final Logger log = LoggerFactory.getLogger(OpenDartProfileServiceImpl.class);
    private static final String SOURCE = "OPENDART";
    private static final String UNMATCHED_SOURCE = "OPENDART_UNMATCHED";
    private static final DateTimeFormatter YYYYMMDD = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final CompanyRepository companyRepository;
    private final OpenDartClient client;
    private final SourceSnapshotWriter snapshotWriter;

    public OpenDartProfileServiceImpl(CompanyRepository companyRepository,
                                      OpenDartClient client,
                                      SourceSnapshotWriter snapshotWriter) {
        this.companyRepository = companyRepository;
        this.client = client;
        this.snapshotWriter = snapshotWriter;
    }

    @Override
    public SyncResult syncProfiles(int limit) {
        int size = Math.max(1, Math.min(limit, 500));
        List<CompanyEntity> companies = companyRepository.findOpenDartCandidates(PageRequest.of(0, size));
        int requested = companies.size();
        if (requested == 0) {
            return new SyncResult(0, 0, 0, 0, 0);
        }
        Set<String> names = companies.stream()
                .map(c -> OpenDartClient.normalizeName(c.getDisplayName()))
                .filter(n -> !n.isEmpty())
                .collect(Collectors.toSet());
        Map<String, OpenDartClient.CorpCodeEntry> bestByNorm = new LinkedHashMap<>();
        try {
            for (OpenDartClient.CorpCodeEntry entry : client.findCorpCodes(names)) {
                bestByNorm.merge(OpenDartClient.normalizeName(entry.corpName()), entry,
                        OpenDartProfileServiceImpl::pickBetter);
            }
        } catch (RuntimeException ex) {
            log.warn("OpenDART corpCode lookup failed: {}", ex.toString());
            return new SyncResult(requested, 0, 0, 0, requested);
        }
        int matched = 0;
        int updated = 0;
        int unmatched = 0;
        int failed = 0;
        for (CompanyEntity company : companies) {
            OpenDartClient.CorpCodeEntry entry =
                    bestByNorm.get(OpenDartClient.normalizeName(company.getDisplayName()));
            if (entry == null) {
                try {
                    snapshotWriter.save(company.getId(), UNMATCHED_SOURCE,
                            String.valueOf(company.getId()), "{}");
                    unmatched++;
                } catch (RuntimeException ex) {
                    failed++;
                    log.warn("OpenDART unmatched marker failed companyId={}: {}",
                            company.getId(), ex.toString());
                }
                continue;
            }
            matched++;
            try {
                OpenDartClient.CompanyInfo info = client.fetchCompany(entry.corpCode());
                apply(company, entry.corpCode(), info);
                companyRepository.save(company);
                snapshotWriter.save(company.getId(), SOURCE, entry.corpCode(), info.rawJson());
                updated++;
            } catch (RuntimeException ex) {
                failed++;
                log.warn("OpenDART company fetch failed companyId={} corpCode={}: {}",
                        company.getId(), entry.corpCode(), ex.toString());
            }
        }
        log.info("OpenDART profile sync done requested={} matched={} updated={} unmatched={} failed={}",
                requested, matched, updated, unmatched, failed);
        return new SyncResult(requested, matched, updated, unmatched, failed);
    }

    private void apply(CompanyEntity company, String corpCode, OpenDartClient.CompanyInfo info) {
        String bizNo = digits(info.bizrNo());
        if (bizNo.length() == 10) {
            company.setBizNo(bizNo);
        }
        String jurirNo = digits(info.jurirNo());
        if (jurirNo.length() == 13) {
            company.setCorpRegNo(jurirNo);
        }
        if (!info.ceoName().isBlank()) {
            String ceo = info.ceoName();
            company.setRepresentativeName(ceo.length() > 100 ? ceo.substring(0, 100) : ceo);
        }
        if (company.getFoundedDate() == null) {
            company.setFoundedDate(parseDate(info.establishedDate()));
        }
        company.setDartCorpCode(corpCode);
        company.setSourceUpdatedAt(LocalDateTime.now());
    }

    private static OpenDartClient.CorpCodeEntry pickBetter(OpenDartClient.CorpCodeEntry a,
                                                            OpenDartClient.CorpCodeEntry b) {
        Comparator<OpenDartClient.CorpCodeEntry> cmp = Comparator
                .comparing((OpenDartClient.CorpCodeEntry e) -> !e.stockCode().isBlank())
                .thenComparing(OpenDartClient.CorpCodeEntry::modifyDate);
        return cmp.compare(a, b) >= 0 ? a : b;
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

    private String digits(String value) {
        return value == null ? "" : value.replaceAll("[^0-9]", "");
    }
}

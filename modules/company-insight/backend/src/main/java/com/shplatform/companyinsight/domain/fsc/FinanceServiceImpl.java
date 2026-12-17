package com.shplatform.companyinsight.domain.fsc;

import com.shplatform.companyinsight.infrastructure.company.CompanyEntity;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import com.shplatform.companyinsight.infrastructure.fsc.FscFinanceClient;
import com.shplatform.companyinsight.infrastructure.snapshot.SourceSnapshotWriter;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
public class FinanceServiceImpl implements FinanceService {

    private static final Logger log = LoggerFactory.getLogger(FinanceServiceImpl.class);
    private static final String SOURCE = "FSC_FINANCE";

    private final CompanyRepository companyRepository;
    private final FscFinanceClient client;
    private final SourceSnapshotWriter snapshotWriter;

    public FinanceServiceImpl(CompanyRepository companyRepository,
                              FscFinanceClient client,
                              SourceSnapshotWriter snapshotWriter) {
        this.companyRepository = companyRepository;
        this.client = client;
        this.snapshotWriter = snapshotWriter;
    }

    @Override
    public SyncResult syncFinance(String bizYear, int limit) {
        if (bizYear == null || !bizYear.matches("\\d{4}")) {
            throw new IllegalArgumentException("bizYear must be 4 digits");
        }
        int size = Math.max(1, Math.min(limit, 500));
        List<CompanyEntity> companies = companyRepository.findByCorpRegNoIsNotNullOrderByIdAsc(PageRequest.of(0, size));
        int processed = 0;
        int rows = 0;
        int failed = 0;
        for (CompanyEntity company : companies) {
            processed++;
            try {
                FscFinanceClient.FetchResult result = client.fetchSummary(company.getCorpRegNo(), bizYear);
                for (FscFinanceClient.Row row : result.rows()) {
                    snapshotWriter.save(company.getId(), SOURCE, row.snapshotKey(), row.payloadJson());
                    rows++;
                }
            } catch (RuntimeException ex) {
                failed++;
                log.warn("FSC sync failed crno={}: {}", company.getCorpRegNo(), ex.toString());
            }
        }
        log.info("FSC finance sync done bizYear={} companies={} rows={} failed={}", bizYear, processed, rows, failed);
        return new SyncResult(processed, rows, failed);
    }
}

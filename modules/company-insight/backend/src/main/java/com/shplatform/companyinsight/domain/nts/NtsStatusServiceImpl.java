package com.shplatform.companyinsight.domain.nts;

import com.shplatform.companyinsight.infrastructure.company.CompanyEntity;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import com.shplatform.companyinsight.infrastructure.nts.NtsBusinessClient;
import com.shplatform.companyinsight.infrastructure.snapshot.SourceSnapshotWriter;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
public class NtsStatusServiceImpl implements NtsStatusService {

    private static final Logger log = LoggerFactory.getLogger(NtsStatusServiceImpl.class);
    private static final String SOURCE = "NTS_BIZ_STATUS";
    private static final int BATCH_SIZE = 100;

    private final CompanyRepository companyRepository;
    private final NtsBusinessClient client;
    private final SourceSnapshotWriter snapshotWriter;

    public NtsStatusServiceImpl(CompanyRepository companyRepository,
                                NtsBusinessClient client,
                                SourceSnapshotWriter snapshotWriter) {
        this.companyRepository = companyRepository;
        this.client = client;
        this.snapshotWriter = snapshotWriter;
    }

    @Override
    public SyncResult syncStatus(int limit) {
        int size = Math.max(1, Math.min(limit, 2000));
        List<CompanyEntity> companies = companyRepository.findByBizNoIsNotNullOrderByIdAsc(PageRequest.of(0, size));
        Map<String, List<CompanyEntity>> byBizNo = new LinkedHashMap<>();
        for (CompanyEntity c : companies) {
            String bizNo = c.getBizNo() == null ? "" : c.getBizNo().replaceAll("[^0-9]", "");
            if (bizNo.length() != 10) continue;
            byBizNo.computeIfAbsent(bizNo, k -> new ArrayList<>()).add(c);
        }
        int requested = byBizNo.size();
        int saved = 0;
        int unmatched = 0;
        int failed = 0;
        List<String> keys = new ArrayList<>(byBizNo.keySet());
        for (int from = 0; from < keys.size(); from += BATCH_SIZE) {
            List<String> chunk = keys.subList(from, Math.min(from + BATCH_SIZE, keys.size()));
            List<NtsBusinessClient.StatusRow> rows;
            try {
                rows = client.fetchStatus(chunk);
            } catch (RuntimeException ex) {
                log.warn("NTS status chunk failed size={}: {}", chunk.size(), ex.toString());
                failed += chunk.size();
                continue;
            }
            Map<String, NtsBusinessClient.StatusRow> rowByBizNo = new LinkedHashMap<>();
            for (NtsBusinessClient.StatusRow row : rows) {
                rowByBizNo.put(row.bizNo(), row);
            }
            for (String bizNo : chunk) {
                NtsBusinessClient.StatusRow row = rowByBizNo.get(bizNo);
                if (row == null) {
                    unmatched++;
                    continue;
                }
                String status = mapStatus(row.bSttCd());
                for (CompanyEntity company : byBizNo.get(bizNo)) {
                    snapshotWriter.save(company.getId(), SOURCE, bizNo, row.rawJson());
                    company.setCompanyStatus(status);
                    company.setSourceUpdatedAt(LocalDateTime.now());
                    companyRepository.save(company);
                    saved++;
                }
            }
        }
        log.info("NTS status sync done requested={} saved={} unmatched={} failed={}",
                requested, saved, unmatched, failed);
        return new SyncResult(requested, saved, unmatched, failed);
    }

    private String mapStatus(String bSttCd) {
        if ("01".equals(bSttCd)) return "ACTIVE";
        if ("02".equals(bSttCd)) return "SUSPENDED";
        if ("03".equals(bSttCd)) return "CLOSED";
        return "UNREGISTERED";
    }
}

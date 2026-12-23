package com.shplatform.companyinsight.domain.region;

import com.shplatform.companyinsight.infrastructure.region.LegalDistrictEntity;
import com.shplatform.companyinsight.infrastructure.region.LegalDistrictRepository;
import com.shplatform.companyinsight.infrastructure.region.StanReginCdClient;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LegalDistrictServiceImpl implements LegalDistrictService {

    private static final Logger log = LoggerFactory.getLogger(LegalDistrictServiceImpl.class);
    private static final int MAX_PAGES = 500;

    private final LegalDistrictRepository repository;
    private final StanReginCdClient client;

    public LegalDistrictServiceImpl(LegalDistrictRepository repository, StanReginCdClient client) {
        this.repository = repository;
        this.client = client;
    }

    @Override
    @Transactional
    public SyncResult syncAll() {
        if (!client.isConfigured()) {
            throw new IllegalStateException("DATA_GO_KR_SERVICE_KEY not configured");
        }
        int requested = 0;
        int saved = 0;
        int pages = 0;
        for (int pageNo = 1; pageNo <= MAX_PAGES; pageNo++) {
            StanReginCdClient.Page page = client.fetchPage(pageNo);
            pages++;
            if (page.rows().isEmpty()) {
                break;
            }
            List<LegalDistrictEntity> entities = page.rows().stream().map(LegalDistrictServiceImpl::toEntity).toList();
            repository.saveAll(entities);
            requested += page.rows().size();
            saved += entities.size();
            log.info("legal district sync page={} rows={} requested={} totalCount={}",
                    pageNo, entities.size(), requested, page.totalCount());
            if (page.totalCount() > 0 && requested >= page.totalCount()) {
                break;
            }
        }
        log.info("legal district sync done requested={} saved={} pages={}", requested, saved, pages);
        return new SyncResult(requested, saved, pages);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LegalDistrictView> search(String q, int limit) {
        if (q == null || q.isBlank()) {
            return List.of();
        }
        int size = Math.max(1, Math.min(limit, 100));
        return repository.findByLocataddNmContainingIgnoreCaseOrderByRegionCdAsc(q.trim(), PageRequest.of(0, size))
                .stream()
                .map(e -> new LegalDistrictView(e.getRegionCd(), e.getLocataddNm(), e.getLocallowNm(),
                        e.getLocathighCd(), e.getLocatOrder()))
                .toList();
    }

    private static LegalDistrictEntity toEntity(StanReginCdClient.Row row) {
        return new LegalDistrictEntity(row.regionCd(), row.sidoCd(), row.sggCd(), row.umdCd(), row.riCd(),
                row.locataddNm(), row.locallowNm(), row.locathighCd(), row.locatOrder(), row.locatRm(), row.adptDe());
    }
}

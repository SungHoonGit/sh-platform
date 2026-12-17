package com.shplatform.companyinsight.domain.sbiz;

import com.shplatform.companyinsight.infrastructure.sbiz.SbizStoreClient;
import com.shplatform.companyinsight.infrastructure.sbiz.SbizStoreEntity;
import com.shplatform.companyinsight.infrastructure.sbiz.SbizStoreRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SbizStoreServiceImpl implements SbizStoreService {

    private static final Logger log = LoggerFactory.getLogger(SbizStoreServiceImpl.class);
    private static final int PAGE_SIZE = 1000;

    private final SbizStoreRepository repository;
    private final SbizStoreClient client;

    public SbizStoreServiceImpl(SbizStoreRepository repository, SbizStoreClient client) {
        this.repository = repository;
        this.client = client;
    }

    @Override
    @Transactional
    public SyncResult syncArea(double swLat, double swLng, double neLat, double neLng, int maxRows) {
        if (swLat >= neLat || swLng >= neLng) {
            throw new IllegalArgumentException("invalid bounds: sw must be less than ne");
        }
        if (swLat < -90 || neLat > 90 || swLng < -180 || neLng > 180) {
            throw new IllegalArgumentException("invalid bounds: out of coordinate range");
        }
        int target = Math.max(1, Math.min(maxRows, 5000));
        int page = 1;
        int total = 0;
        int inserted = 0;
        int updated = 0;
        int failed = 0;
        while (total < target) {
            int rowsPerPage = Math.min(PAGE_SIZE, target - total);
            SbizStoreClient.FetchResult result;
            try {
                result = client.fetchRectangle(swLng, swLat, neLng, neLat, page, rowsPerPage);
            } catch (RuntimeException ex) {
                if (page == 1) throw ex;
                log.warn("SBIZ sync stopped at page={}: {}", page, ex.toString());
                failed++;
                break;
            }
            if (result.rows().isEmpty()) break;
            for (SbizStoreClient.StoreRow row : result.rows()) {
                if (total >= target) break;
                total++;
                if (row.bizesId() == null || row.bizesNm() == null) {
                    failed++;
                    continue;
                }
                try {
                    java.util.Optional<SbizStoreEntity> existing = repository.findByBizesId(row.bizesId());
                    boolean exists = existing.isPresent();
                    SbizStoreEntity e = existing.orElseGet(SbizStoreEntity::new);
                    e.setBizesId(row.bizesId());
                    e.setBizesNm(truncate(row.bizesNm(), 200));
                    e.setBrchNm(truncate(row.brchNm(), 100));
                    e.setIndsLclsCd(row.indsLclsCd());
                    e.setIndsLclsNm(truncate(row.indsLclsNm(), 50));
                    e.setIndsMclsCd(row.indsMclsCd());
                    e.setIndsMclsNm(truncate(row.indsMclsNm(), 50));
                    e.setIndsSclsCd(row.indsSclsCd());
                    e.setIndsSclsNm(truncate(row.indsSclsNm(), 100));
                    e.setKsicCd(row.ksicCd());
                    e.setKsicNm(truncate(row.ksicNm(), 100));
                    e.setCtprvnCd(row.ctprvnCd());
                    e.setCtprvnNm(row.ctprvnNm());
                    e.setSignguCd(row.signguCd());
                    e.setSignguNm(row.signguNm());
                    e.setAdongCd(row.adongCd());
                    e.setAdongNm(row.adongNm());
                    e.setLnoAdr(truncate(row.lnoAdr(), 500));
                    e.setRdnmAdr(truncate(row.rdnmAdr(), 500));
                    e.setNewZipcd(row.newZipcd());
                    e.setLat(row.lat() == null ? null : BigDecimal.valueOf(row.lat()));
                    e.setLon(row.lon() == null ? null : BigDecimal.valueOf(row.lon()));
                    e.setStdrYm(row.stdrYm());
                    e.setCollectedAt(LocalDateTime.now());
                    repository.save(e);
                    if (exists) updated++; else inserted++;
                } catch (Exception ex) {
                    failed++;
                    if (failed <= 5) log.warn("SBIZ row skip: {}", ex.toString());
                }
            }
            if ((long) page * rowsPerPage >= result.totalCount()) break;
            page++;
        }
        log.info("SBIZ sync done bbox=[{},{}]-[{},{}] total={} inserted={} updated={} failed={}",
                swLat, swLng, neLat, neLng, total, inserted, updated, failed);
        return new SyncResult(total, inserted, updated, failed);
    }

    @Override
    public List<StoreMapPoint> mapPoints(double swLat, double swLng, double neLat, double neLng,
                                         String q, int limit) {
        int size = Math.max(1, Math.min(limit, 500));
        String keyword = q == null ? "" : q.trim();
        return repository.findMapStores(swLat, swLng, neLat, neLng, keyword, size).stream()
                .map(r -> new StoreMapPoint(
                        ((Number) r[0]).longValue(),
                        (String) r[1],
                        (String) r[2],
                        (String) r[3],
                        (String) r[4],
                        (String) r[5],
                        ((Number) r[6]).doubleValue(),
                        ((Number) r[7]).doubleValue()))
                .toList();
    }

    private String truncate(String v, int max) {
        return v == null ? null : (v.length() > max ? v.substring(0, max) : v);
    }
}

package com.shplatform.companyinsight.domain.geocode;

import com.shplatform.companyinsight.domain.sync.SyncProgressListener;
import com.shplatform.companyinsight.infrastructure.address.CompanyAddressEntity;
import com.shplatform.companyinsight.infrastructure.address.CompanyAddressRepository;
import com.shplatform.companyinsight.infrastructure.geocode.NaverGeocodingClient;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

/**
 * 대기 주소를 Naver Geocoding API로 좌표 변환한다.
 * API 호출이 포함되므로 전체를 하나의 트랜잭션으로 묶지 않고 건별 저장한다.
 */
@Service
public class GeocodingServiceImpl implements GeocodingService {

    private static final Logger log = LoggerFactory.getLogger(GeocodingServiceImpl.class);
    private static final int MAX_LIMIT = 200;
    private static final long DELAY_MS = 100;

    private static final String SOURCE_NAVER = "NAVER";
    private static final String SOURCE_POSTAL = "OSM_NOMINATIM_POSTAL";

    private final CompanyAddressRepository addressRepository;
    private final NaverGeocodingClient client;
    private final PostalCentroidService postalCentroidService;

    public GeocodingServiceImpl(CompanyAddressRepository addressRepository, NaverGeocodingClient client,
                                PostalCentroidService postalCentroidService) {
        this.addressRepository = addressRepository;
        this.client = client;
        this.postalCentroidService = postalCentroidService;
    }

    @Override
    public Result geocodePending(int limit) {
        return geocodePending(limit, null);
    }

    @Override
    public Result geocodePending(int limit, SyncProgressListener listener) {
        int size = Math.max(1, Math.min(limit, MAX_LIMIT));
        List<CompanyAddressEntity> rows = addressRepository.findPendingGeocode(PageRequest.of(0, size));
        int processed = 0;
        int matched = 0;
        int failed = 0;
        int approximate = 0;
        for (int i = 0; i < rows.size(); i++) {
            CompanyAddressEntity row = rows.get(i);
            Optional<NaverGeocodingClient.Coordinate> coord;
            try {
                coord = client.geocode(row.getAddressText());
            } catch (RuntimeException ex) {
                log.warn("Geocode aborted at address id={}: {}", row.getId(), ex.toString());
                break;
            }
            processed++;
            if (coord.isPresent()) {
                row.markMatched(scale(coord.get().latitude()), scale(coord.get().longitude()), SOURCE_NAVER);
                matched++;
            } else {
                Optional<GeocodeCoordinate> centroid = postalCentroidService.findCached(row.getPostalCode());
                if (centroid.isPresent()) {
                    row.markMatched(scale(centroid.get().latitude()), scale(centroid.get().longitude()), SOURCE_POSTAL);
                    matched++;
                    approximate++;
                } else {
                    row.markFailed();
                    failed++;
                }
            }
            addressRepository.save(row);
            notifyProgress(listener, processed, "matched=" + matched + ", failed=" + failed);
            if (i < rows.size() - 1 && !sleep()) {
                break;
            }
        }
        long remaining = addressRepository.countPendingGeocode();
        log.info("Geocode batch done processed={} matched={} approximate={} failed={} remaining={}",
                processed, matched, approximate, failed, remaining);
        notifyProgress(listener, processed,
                "matched=" + matched + ", failed=" + failed + ", remaining=" + remaining);
        return new Result(processed, matched, failed, remaining, approximate);
    }

    private void notifyProgress(SyncProgressListener listener, int processed, String detail) {
        if (listener == null) return;
        try {
            listener.update(processed, 0, detail);
        } catch (RuntimeException ex) {
            log.debug("Geocode progress listener failed: {}", ex.toString());
        }
    }

    private BigDecimal scale(double value) {
        return BigDecimal.valueOf(value).setScale(7, RoundingMode.HALF_UP);
    }

    private boolean sleep() {
        try {
            Thread.sleep(DELAY_MS);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}

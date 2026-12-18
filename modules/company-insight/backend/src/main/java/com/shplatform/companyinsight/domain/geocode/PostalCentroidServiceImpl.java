package com.shplatform.companyinsight.domain.geocode;

import com.shplatform.companyinsight.infrastructure.address.CompanyAddressRepository;
import com.shplatform.companyinsight.infrastructure.geocode.OsmPostalCentroidClient;
import com.shplatform.companyinsight.infrastructure.geocode.PostalCodeCentroidEntity;
import com.shplatform.companyinsight.infrastructure.geocode.PostalCodeCentroidRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * 우편번호 중심점을 DB에 캐시하고, 미캐시 우편번호를 백그라운드에서 순차 조회한다.
 */
@Service
public class PostalCentroidServiceImpl implements PostalCentroidService {

    private static final Logger log = LoggerFactory.getLogger(PostalCentroidServiceImpl.class);
    private static final String SOURCE_CODE = "OSM_NOMINATIM";
    private static final int IDLE_SKIP_TICKS = 39;
    private static final int ERROR_SKIP_TICKS = 9;

    private final CompanyAddressRepository addressRepository;
    private final PostalCodeCentroidRepository centroidRepository;
    private final OsmPostalCentroidClient client;
    private final boolean enabled;
    private int idleSkips;

    public PostalCentroidServiceImpl(CompanyAddressRepository addressRepository,
                                     PostalCodeCentroidRepository centroidRepository,
                                     OsmPostalCentroidClient client,
                                     @Value("${company-insight.geocode.postal-centroid-enabled:true}") boolean enabled) {
        this.addressRepository = addressRepository;
        this.centroidRepository = centroidRepository;
        this.client = client;
        this.enabled = enabled;
    }

    @Override
    public Optional<GeocodeCoordinate> findCached(String postalCode) {
        String normalized = normalize(postalCode);
        if (normalized == null) {
            return Optional.empty();
        }
        return centroidRepository.findById(normalized)
                .filter(e -> e.getLatitude() != null && e.getLongitude() != null)
                .map(e -> new GeocodeCoordinate(e.getLatitude().doubleValue(), e.getLongitude().doubleValue()));
    }

    /**
     * 아직 캐시가 없는 우편번호 하나를 조회해 저장한다.
     * Nominatim 공개 인스턴스 정책을 지키기 위해 호출 간격은 1.5초 이상으로 둔다.
     */
    @Scheduled(fixedDelayString = "${company-insight.geocode.postal-centroid-delay-ms:1500}",
            initialDelayString = "${company-insight.geocode.postal-centroid-initial-delay-ms:20000}")
    public void warmNext() {
        if (!enabled) {
            return;
        }
        if (idleSkips > 0) {
            idleSkips--;
            return;
        }
        List<String> codes = addressRepository.findPostalCodesWithoutCentroid(PageRequest.of(0, 1));
        if (codes.isEmpty()) {
            idleSkips = IDLE_SKIP_TICKS;
            return;
        }
        String raw = codes.get(0);
        String postalCode = normalize(raw);
        if (postalCode == null) {
            save(raw == null ? "" : raw.trim(), null, null);
            return;
        }
        try {
            Optional<GeocodeCoordinate> coordinate = client.lookup(postalCode);
            GeocodeCoordinate c = coordinate.orElse(null);
            save(postalCode, c == null ? null : scale(c.latitude()), c == null ? null : scale(c.longitude()));
            log.info("postal centroid cached code={} found={}", postalCode, coordinate.isPresent());
        } catch (RuntimeException ex) {
            idleSkips = ERROR_SKIP_TICKS;
            log.warn("postal centroid lookup failed code={}: {}", postalCode, ex.toString());
        }
    }

    private void save(String postalCode, BigDecimal latitude, BigDecimal longitude) {
        centroidRepository.save(new PostalCodeCentroidEntity(postalCode, latitude, longitude, SOURCE_CODE));
    }

    private BigDecimal scale(double value) {
        return BigDecimal.valueOf(value).setScale(7, RoundingMode.HALF_UP);
    }

    private String normalize(String postalCode) {
        if (postalCode == null) {
            return null;
        }
        String digits = postalCode.replaceAll("[^0-9]", "");
        return digits.length() == 5 ? digits : null;
    }
}

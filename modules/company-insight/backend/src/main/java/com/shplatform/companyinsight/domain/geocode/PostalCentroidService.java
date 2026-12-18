package com.shplatform.companyinsight.domain.geocode;

import java.util.Optional;

/**
 * 우편번호 중심점(근사 좌표) 조회 서비스.
 */
public interface PostalCentroidService {

    /**
     * 캐시된 우편번호 중심점을 조회한다.
     *
     * @param postalCode 5자리 우편번호
     * @return 캐시된 좌표(없거나 조회 실패 이력이면 empty)
     */
    Optional<GeocodeCoordinate> findCached(String postalCode);
}

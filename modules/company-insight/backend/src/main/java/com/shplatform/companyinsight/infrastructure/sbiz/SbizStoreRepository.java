package com.shplatform.companyinsight.infrastructure.sbiz;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SbizStoreRepository extends JpaRepository<SbizStoreEntity, Long> {
    Optional<SbizStoreEntity> findByBizesId(String bizesId);

    /**
     * 지도 영역 내 상가업소를 조회한다.
     *
     * @return [id, bizes_id, bizes_nm, inds_mcls_nm, inds_scls_nm, rdnm_adr, lat, lon]
     */
    @Query(value = """
            SELECT s.id, s.bizes_id, s.bizes_nm, s.inds_mcls_nm, s.inds_scls_nm, s.rdnm_adr, s.lat, s.lon
            FROM sbiz_stores s
            WHERE s.lat IS NOT NULL AND s.lon IS NOT NULL
              AND s.lat BETWEEN :swLat AND :neLat
              AND s.lon BETWEEN :swLng AND :neLng
              AND (:q = '' OR s.bizes_nm LIKE CONCAT('%', :q, '%'))
            ORDER BY s.bizes_nm ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<Object[]> findMapStores(@Param("swLat") double swLat, @Param("swLng") double swLng,
            @Param("neLat") double neLat, @Param("neLng") double neLng,
            @Param("q") String q, @Param("limit") int limit);
}

package com.shplatform.companyinsight.infrastructure.company;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CompanyRepository extends JpaRepository<CompanyEntity, Long> {
    List<CompanyEntity> findByDisplayNameContainingIgnoreCaseOrderByDisplayNameAsc(String q, Pageable pageable);
    Optional<CompanyEntity> findFirstByBizNo(String bizNo);
    List<CompanyEntity> findByBizNoIsNotNullOrderByIdAsc(Pageable pageable);
    List<CompanyEntity> findByCorpRegNoIsNotNullOrderByIdAsc(Pageable pageable);

    /**
     * 지도 영역(bounding box) 내 좌표가 있는 회사 주소를 조회한다.
     *
     * @return [company_id, display_name, latitude, longitude, address_text]
     */
    @Query(value = """
            SELECT c.id, c.display_name, a.latitude, a.longitude, a.address_text
            FROM company_addresses a
            JOIN companies c ON c.id = a.company_id
            WHERE a.latitude IS NOT NULL AND a.longitude IS NOT NULL
              AND a.latitude BETWEEN :swLat AND :neLat
              AND a.longitude BETWEEN :swLng AND :neLng
            ORDER BY a.is_primary DESC, c.display_name ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<Object[]> findMapPoints(@Param("swLat") double swLat, @Param("swLng") double swLng,
            @Param("neLat") double neLat, @Param("neLng") double neLng, @Param("limit") int limit);
}

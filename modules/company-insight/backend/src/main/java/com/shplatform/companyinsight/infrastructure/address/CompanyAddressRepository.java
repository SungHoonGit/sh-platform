package com.shplatform.companyinsight.infrastructure.address;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CompanyAddressRepository extends JpaRepository<CompanyAddressEntity, Long> {

    boolean existsByCompanyIdAndAddressTypeAndAddressText(Long companyId, String addressType, String addressText);

    boolean existsByCompanyId(Long companyId);

    List<CompanyAddressEntity> findByCompanyIdOrderByIsPrimaryDescIdAsc(Long companyId);

    /**
     * 아직 좌표가 없고 지오코딩 대기(PENDING/FAILED/NULL) 상태인 주소를 오래된 순으로 조회한다.
     */
    @Query("""
            SELECT a FROM CompanyAddressEntity a
            WHERE a.latitude IS NULL
              AND (a.geocodeStatus IS NULL OR a.geocodeStatus IN ('PENDING', 'FAILED'))
            ORDER BY a.id ASC
            """)
    List<CompanyAddressEntity> findPendingGeocode(Pageable pageable);

    @Query("""
            SELECT COUNT(a) FROM CompanyAddressEntity a
            WHERE a.latitude IS NULL
              AND (a.geocodeStatus IS NULL OR a.geocodeStatus IN ('PENDING', 'FAILED'))
            """)
    long countPendingGeocode();

    @Query("""
            SELECT COUNT(a) FROM CompanyAddressEntity a
            WHERE a.latitude IS NOT NULL AND a.longitude IS NOT NULL
            """)
    long countGeocoded();
}

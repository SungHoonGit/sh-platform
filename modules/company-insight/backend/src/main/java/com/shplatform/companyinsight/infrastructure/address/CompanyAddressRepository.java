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
     * 아직 좌표가 없고 지오코딩 대기(PENDING/NULL/FAILED) 상태인 주소를 조회한다.
     * 실패 이력이 대기 주소를 막지 않도록 PENDING/NULL을 먼저 처리한다.
     */
    @Query("""
            SELECT a FROM CompanyAddressEntity a
            WHERE a.latitude IS NULL
              AND (a.geocodeStatus IS NULL OR a.geocodeStatus IN ('PENDING', 'FAILED'))
            ORDER BY CASE WHEN a.geocodeStatus = 'FAILED' THEN 1 ELSE 0 END, a.id ASC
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

    List<CompanyAddressEntity> findByLegalCodeIsNullOrderByIdAsc(Pageable pageable);

    @Query("""
            SELECT a FROM CompanyAddressEntity a
            WHERE a.legalCode IS NULL AND a.id > :lastId
            ORDER BY a.id ASC
            """)
    List<CompanyAddressEntity> findUnmappedAfter(@org.springframework.data.repository.query.Param("lastId") Long lastId,
                                                  Pageable pageable);

    long countByLegalCodeIsNull();

    /**
     * 좌표 미변환 주소에 쓰이는 우편번호 중 아직 중심점 캐시가 없는 값을 조회한다.
     */
    @Query("""
            SELECT DISTINCT a.postalCode FROM CompanyAddressEntity a
            WHERE a.latitude IS NULL
              AND a.postalCode IS NOT NULL
              AND LENGTH(a.postalCode) = 5
              AND NOT EXISTS (
                  SELECT p.postalCode FROM PostalCodeCentroidEntity p WHERE p.postalCode = a.postalCode
              )
            ORDER BY a.postalCode ASC
            """)
    List<String> findPostalCodesWithoutCentroid(Pageable pageable);
}

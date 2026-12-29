package com.shplatform.companyinsight.infrastructure.company;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CompanyRepository extends JpaRepository<CompanyEntity, Long> {
    List<CompanyEntity> findByDisplayNameContainingIgnoreCaseOrderByDisplayNameAsc(String q, Pageable pageable);
    List<CompanyEntity> findByBizNoContainingOrderByDisplayNameAsc(String q, Pageable pageable);
    List<CompanyEntity> findByIndustryNameContainingIgnoreCaseOrderByDisplayNameAsc(String q, Pageable pageable);
    Optional<CompanyEntity> findFirstByBizNo(String bizNo);

    @Query("SELECT COUNT(c) FROM CompanyEntity c WHERE c.bizNo IS NOT NULL AND LENGTH(TRIM(c.bizNo)) = 10")
    long countWithTenDigitBizNo();

    @Query("SELECT COUNT(c) FROM CompanyEntity c WHERE c.corpRegNo IS NOT NULL")
    long countWithCorpRegNo();

    @Query("SELECT COUNT(c) FROM CompanyEntity c WHERE c.dartCorpCode IS NOT NULL")
    long countWithDartCorpCode();

    @Query("SELECT COUNT(c) FROM CompanyEntity c WHERE c.representativeName IS NOT NULL")
    long countWithRepresentative();

    /** OpenDART corp_code가 없고 미매칭으로 표시되지 않은 회사를 조회한다. */
    @Query("""
            SELECT c FROM CompanyEntity c
            WHERE c.dartCorpCode IS NULL
              AND NOT EXISTS (
                  SELECT s.id FROM SourceSnapshotEntity s
                  WHERE s.companyId = c.id AND s.sourceCode = 'OPENDART_UNMATCHED'
              )
            ORDER BY c.id ASC
            """)
    List<CompanyEntity> findOpenDartCandidates(Pageable pageable);

    @Query("""
            SELECT COUNT(c) FROM CompanyEntity c
            WHERE c.dartCorpCode IS NULL
              AND NOT EXISTS (
                  SELECT s.id FROM SourceSnapshotEntity s
                  WHERE s.companyId = c.id AND s.sourceCode = 'OPENDART_UNMATCHED'
              )
            """)
    long countOpenDartCandidates();

    /** 사업자등록번호가 10자리이고 NTS 스냅샷이 없는 회사를 조회한다. */
    @Query("""
            SELECT c FROM CompanyEntity c
            WHERE c.bizNo IS NOT NULL AND LENGTH(TRIM(c.bizNo)) = 10
              AND NOT EXISTS (
                  SELECT s.id FROM SourceSnapshotEntity s
                  WHERE s.companyId = c.id AND s.sourceCode = 'NTS_BIZ_STATUS'
              )
            ORDER BY c.id ASC
            """)
    List<CompanyEntity> findByBizNoIsNotNullOrderByIdAsc(Pageable pageable);

    @Query("""
            SELECT COUNT(c) FROM CompanyEntity c
            WHERE c.bizNo IS NOT NULL AND LENGTH(TRIM(c.bizNo)) = 10
              AND NOT EXISTS (
                  SELECT s.id FROM SourceSnapshotEntity s
                  WHERE s.companyId = c.id AND s.sourceCode = 'NTS_BIZ_STATUS'
              )
            """)
    long countNtsCandidates();

    /** 사업자등록번호가 10자리이고 고용/산재보험 데이터가 없는 회사를 조회한다. */
    @Query("""
            SELECT c FROM CompanyEntity c
            WHERE c.bizNo IS NOT NULL AND LENGTH(TRIM(c.bizNo)) = 10
              AND NOT EXISTS (
                  SELECT e.id FROM EmploymentInsuranceEntity e WHERE e.companyId = c.id
              )
            ORDER BY c.id ASC
            """)
    List<CompanyEntity> findInsuranceCandidates(Pageable pageable);

    @Query("""
            SELECT COUNT(c) FROM CompanyEntity c
            WHERE c.bizNo IS NOT NULL AND LENGTH(TRIM(c.bizNo)) = 10
              AND NOT EXISTS (
                  SELECT e.id FROM EmploymentInsuranceEntity e WHERE e.companyId = c.id
              )
            """)
    long countInsuranceCandidates();

    /**
     * 기업기본정보(FSC_CORP_BASIC) 스냅샷이 아직 없는 회사를 조회한다.
     */
    @Query("""
            SELECT c FROM CompanyEntity c
            WHERE NOT EXISTS (
                SELECT s.id FROM SourceSnapshotEntity s
                WHERE s.companyId = c.id AND s.sourceCode = 'FSC_CORP_BASIC'
            )
            ORDER BY c.id ASC
            """)
    List<CompanyEntity> findProfileCandidates(Pageable pageable);

    @Query("""
            SELECT COUNT(c) FROM CompanyEntity c
            WHERE NOT EXISTS (
                SELECT s.id FROM SourceSnapshotEntity s
                WHERE s.companyId = c.id AND s.sourceCode = 'FSC_CORP_BASIC'
            )
            """)
    long countProfileCandidates();

    /** 해당 사업연도 FSC_FINANCE 스냅샷이 없는 법인등록번호 보유 회사를 조회한다. */
    @Query("""
            SELECT c FROM CompanyEntity c
            WHERE c.corpRegNo IS NOT NULL
              AND NOT EXISTS (
                  SELECT s.id FROM SourceSnapshotEntity s
                  WHERE s.companyId = c.id AND s.sourceCode = 'FSC_FINANCE'
                    AND s.snapshotKey LIKE CONCAT(c.corpRegNo, '-', :bizYear, '-%')
              )
            ORDER BY c.id ASC
            """)
    List<CompanyEntity> findFinanceCandidates(@Param("bizYear") String bizYear, Pageable pageable);

    @Query("""
            SELECT COUNT(c) FROM CompanyEntity c
            WHERE c.corpRegNo IS NOT NULL
              AND NOT EXISTS (
                  SELECT s.id FROM SourceSnapshotEntity s
                  WHERE s.companyId = c.id AND s.sourceCode = 'FSC_FINANCE'
                    AND s.snapshotKey LIKE CONCAT(c.corpRegNo, '-', :bizYear, '-%')
              )
            """)
    long countFinanceCandidates(@Param("bizYear") String bizYear);

    /**
     * 검색 유형에 따라 회사명/사업자등록번호/주소/업종을 부분일치로 검색한다.
     *
     * @param q 검색어(회사명·주소·업종)
     * @param digits 검색어에서 추출한 숫자(비어 있으면 사업자번호 조건 무시)
     * @param type 검색 유형(ALL/NAME/BIZ_NO/ADDRESS/INDUSTRY)
     */
    @Query("""
            SELECT DISTINCT c FROM CompanyEntity c
            LEFT JOIN CompanyAddressEntity a ON a.companyId = c.id
            WHERE (:type = 'ALL' AND (
                       LOWER(c.displayName) LIKE LOWER(CONCAT('%', :q, '%'))
                       OR (:digits <> '' AND c.bizNo LIKE CONCAT('%', :digits, '%'))
                       OR LOWER(a.addressText) LIKE LOWER(CONCAT('%', :q, '%'))
                       OR LOWER(c.industryName) LIKE LOWER(CONCAT('%', :q, '%'))
                   ))
               OR (:type = 'NAME' AND LOWER(c.displayName) LIKE LOWER(CONCAT('%', :q, '%')))
               OR (:type = 'BIZ_NO' AND :digits <> '' AND c.bizNo LIKE CONCAT('%', :digits, '%'))
               OR (:type = 'ADDRESS' AND LOWER(a.addressText) LIKE LOWER(CONCAT('%', :q, '%')))
               OR (:type = 'INDUSTRY' AND LOWER(c.industryName) LIKE LOWER(CONCAT('%', :q, '%')))
            ORDER BY c.displayName ASC
            """)
    List<CompanyEntity> searchCompanies(@Param("q") String q, @Param("digits") String digits,
            @Param("type") String type, Pageable pageable);

    @Query(value = """
            SELECT DISTINCT c.* FROM companies c
            JOIN company_addresses a ON a.company_id = c.id
            WHERE MATCH(a.address_text) AGAINST (:q IN NATURAL LANGUAGE MODE)
            ORDER BY c.display_name ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<CompanyEntity> searchByAddressText(@Param("q") String q, @Param("limit") int limit);

    /**
     * 검색어·유형으로 좌표가 있는 회사를 조회한다(지도 마커용).
     *
     * @return [company_id, display_name, latitude, longitude, address_text, company_status, industry_name, employee_count]
     */
    @Query(value = """
            SELECT c.id, c.display_name, a.latitude, a.longitude, a.address_text,
                   c.company_status, c.industry_name, c.employee_count
            FROM company_addresses a
            JOIN companies c ON c.id = a.company_id
            WHERE a.latitude IS NOT NULL AND a.longitude IS NOT NULL
              AND (
                  (:type = 'ALL' AND (
                      LOWER(c.display_name) LIKE LOWER(CONCAT('%', :q, '%'))
                      OR (:digits <> '' AND c.biz_no LIKE CONCAT('%', :digits, '%'))
                      OR LOWER(a.address_text) LIKE LOWER(CONCAT('%', :q, '%'))
                      OR LOWER(c.industry_name) LIKE LOWER(CONCAT('%', :q, '%'))
                  ))
                  OR (:type = 'NAME' AND LOWER(c.display_name) LIKE LOWER(CONCAT('%', :q, '%')))
                  OR (:type = 'BIZ_NO' AND :digits <> '' AND c.biz_no LIKE CONCAT('%', :digits, '%'))
                  OR (:type = 'ADDRESS' AND LOWER(a.address_text) LIKE LOWER(CONCAT('%', :q, '%')))
                  OR (:type = 'INDUSTRY' AND LOWER(c.industry_name) LIKE LOWER(CONCAT('%', :q, '%')))
              )
            ORDER BY a.is_primary DESC, c.display_name ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<Object[]> searchMapPoints(@Param("q") String q, @Param("digits") String digits,
            @Param("type") String type, @Param("limit") int limit);

    /**
     * 지도 영역(bounding box) 내 좌표가 있는 회사 주소를 조회한다.
     *
     * @return [company_id, display_name, latitude, longitude, address_text, company_status, industry_name, employee_count]
     */
    @Query(value = """
            SELECT c.id, c.display_name, a.latitude, a.longitude, a.address_text,
                   c.company_status, c.industry_name, c.employee_count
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

    /**
     * 법정동 코드 접두 단위로 회사 수를 집계한다(좌표 또는 우편번호 중심점 기준 bbox 필터).
     *
     * @return [prefix_code, company_count, avg_lat, avg_lng, region_name]
     */
    @Query(value = """
            SELECT SUBSTRING(a.legal_code, 1, :prefixLen) AS code,
                   COUNT(DISTINCT a.company_id) AS cnt,
                   AVG(COALESCE(a.latitude, p.latitude)) AS lat,
                   AVG(COALESCE(a.longitude, p.longitude)) AS lng,
                   COALESCE(MAX(d.locallow_nm), SUBSTRING(a.legal_code, 1, :prefixLen)) AS nm
            FROM company_addresses a
            LEFT JOIN postal_code_centroids p ON p.postal_code = a.postal_code
            LEFT JOIN legal_districts d ON d.region_cd = CONCAT(SUBSTRING(a.legal_code, 1, :prefixLen), :zeros)
            WHERE a.legal_code IS NOT NULL
              AND COALESCE(a.latitude, p.latitude) BETWEEN :swLat AND :neLat
              AND COALESCE(a.longitude, p.longitude) BETWEEN :swLng AND :neLng
            GROUP BY SUBSTRING(a.legal_code, 1, :prefixLen)
            ORDER BY cnt DESC
            LIMIT 500
            """, nativeQuery = true)
    List<Object[]> findLegalClusters(@Param("swLat") double swLat, @Param("swLng") double swLng,
            @Param("neLat") double neLat, @Param("neLng") double neLng,
            @Param("prefixLen") int prefixLen, @Param("zeros") String zeros);

    @Query(value = """
            SELECT c.id, c.display_name, a.latitude, a.longitude, a.address_text,
                   c.company_status, c.industry_name, c.employee_count
            FROM company_addresses a
            JOIN companies c ON c.id = a.company_id
            WHERE a.latitude IS NOT NULL AND a.longitude IS NOT NULL
              AND a.company_id IN (:ids)
            ORDER BY a.is_primary DESC, c.display_name ASC
            LIMIT 500
            """, nativeQuery = true)
    List<Object[]> findMapPointsByCompanyIds(@Param("ids") java.util.Collection<Long> ids);
}

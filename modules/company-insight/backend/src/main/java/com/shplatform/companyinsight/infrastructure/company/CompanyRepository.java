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

    @Query("SELECT COUNT(c) FROM CompanyEntity c WHERE c.bizNo IS NOT NULL AND LENGTH(TRIM(c.bizNo)) = 10")
    long countWithTenDigitBizNo();

    @Query("SELECT COUNT(c) FROM CompanyEntity c WHERE c.corpRegNo IS NOT NULL")
    long countWithCorpRegNo();

    @Query("SELECT COUNT(c) FROM CompanyEntity c WHERE c.dartCorpCode IS NOT NULL")
    long countWithDartCorpCode();

    @Query("SELECT COUNT(c) FROM CompanyEntity c WHERE c.representativeName IS NOT NULL")
    long countWithRepresentative();

    /** OpenDART corp_code가 없는 회사를 조회한다. */
    @Query("""
            SELECT c FROM CompanyEntity c
            WHERE c.dartCorpCode IS NULL
            ORDER BY c.id ASC
            """)
    List<CompanyEntity> findOpenDartCandidates(Pageable pageable);

    /** 사업자등록번호가 10자리인 회사를 조회한다(고용/산재보험 조회 대상). */
    @Query("""
            SELECT c FROM CompanyEntity c
            WHERE c.bizNo IS NOT NULL AND LENGTH(TRIM(c.bizNo)) = 10
            ORDER BY c.id ASC
            """)
    List<CompanyEntity> findInsuranceCandidates(Pageable pageable);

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

    /**
     * 검색어·유형으로 좌표가 있는 회사를 조회한다(지도 마커용).
     *
     * @return [company_id, display_name, latitude, longitude, address_text]
     */
    @Query(value = """
            SELECT c.id, c.display_name, a.latitude, a.longitude, a.address_text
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

package com.shplatform.companyinsight.infrastructure.nps;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NpsWorkplaceMonthlyRepository extends JpaRepository<NpsWorkplaceMonthlyEntity, Long> {
    boolean existsByBizNoAndReferenceYyyymmAndWorkplaceNameNorm(String bizNo, String referenceYyyymm, String workplaceNameNorm);

    List<NpsWorkplaceMonthlyEntity> findTop60ByCompanyIdOrderByReferenceYyyymmDescIdDesc(Long companyId);

    /** 회사의 최신 기준월 사업장 목록을 가입자 수 내림차순으로 조회한다. */
    @Query("""
            SELECT n FROM NpsWorkplaceMonthlyEntity n
            WHERE n.companyId = :companyId
              AND n.referenceYyyymm = (
                  SELECT MAX(m.referenceYyyymm) FROM NpsWorkplaceMonthlyEntity m WHERE m.companyId = :companyId
              )
            ORDER BY COALESCE(n.subscriberCount, 0) DESC, n.id ASC
            """)
    List<NpsWorkplaceMonthlyEntity> findLatestWorkplaces(@Param("companyId") Long companyId);

    Optional<NpsWorkplaceMonthlyEntity> findFirstByBizNoOrderByIdAsc(String bizNo);

    @Query("SELECT COUNT(DISTINCT n.companyId) FROM NpsWorkplaceMonthlyEntity n WHERE n.companyId IS NOT NULL")
    long countDistinctCompanies();

    @Query("SELECT COUNT(DISTINCT n.referenceYyyymm) FROM NpsWorkplaceMonthlyEntity n")
    long countDistinctMonths();

    @Query(value = """
            SELECT COUNT(*) FROM (
                SELECT n.company_id, n.biz_no
                FROM nps_workplace_monthly n
                WHERE n.company_id IS NOT NULL AND n.biz_no IS NOT NULL
                GROUP BY n.company_id, n.biz_no
            ) t
            """, nativeQuery = true)
    long countHistoryTargets();

    @Query("SELECT MAX(n.referenceYyyymm) FROM NpsWorkplaceMonthlyEntity n")
    String findLatestReferenceYyyymm();

    /** 월별 이력이 부족한 회사(사업자번호)를 이력이 적은 순으로 조회한다. */
    @Query(value = """
            SELECT n.company_id, n.biz_no, COUNT(DISTINCT n.reference_yyyymm) AS month_count
            FROM nps_workplace_monthly n
            WHERE n.company_id IS NOT NULL AND n.biz_no IS NOT NULL
            GROUP BY n.company_id, n.biz_no
            HAVING COUNT(DISTINCT n.reference_yyyymm) < :months
            ORDER BY month_count ASC, n.company_id ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<Object[]> findHistoryCandidates(@Param("months") int months, @Param("limit") int limit);

    /** 월별 이력이 부족한 회사(사업자번호) 수를 조회한다. */
    @Query(value = """
            SELECT COUNT(*) FROM (
                SELECT n.company_id, n.biz_no
                FROM nps_workplace_monthly n
                WHERE n.company_id IS NOT NULL AND n.biz_no IS NOT NULL
                GROUP BY n.company_id, n.biz_no
                HAVING COUNT(DISTINCT n.reference_yyyymm) < :months
            ) t
            """, nativeQuery = true)
    long countHistoryCandidates(@Param("months") int months);
}

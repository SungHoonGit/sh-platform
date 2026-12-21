package com.shplatform.companyinsight.domain.admin;

import com.shplatform.companyinsight.domain.sync.SyncStatusService;
import java.util.List;

public interface AdminDashboardService {

    /**
     * 관리자 대시보드 요약과 최근 동기화 실행 이력을 조회한다.
     *
     * @return 요약 + 최근 실행 이력
     */
    DashboardResponse dashboard();

    /**
     * 동기화 실행 이력을 조건으로 검색한다.
     *
     * @param source 출처 코드(빈 값이면 전체)
     * @param status 상태(빈 값이면 전체)
     * @param q 검색어(출처·메시지)
     * @param page 페이지(0부터)
     * @param size 페이지 크기(1~100)
     * @return 페이지 결과
     */
    PageView<IngestionRunView> runs(String source, String status, String q, int page, int size);

    record DashboardResponse(
            DashboardSummary summary,
            List<SyncStatusService.SourceStatus> syncStatuses,
            List<IngestionRunView> recentRuns) {}

    record DashboardSummary(
            long companies,
            long bizNo10,
            long corpRegNo,
            long dartCorpCode,
            long representative,
            long npsRows,
            long npsCompanies,
            long npsMonths,
            String npsLatestMonth,
            long ntsSnapshots,
            long fscProfileSnapshots,
            long fscFinanceSnapshots,
            long opendartSnapshots,
            long insuranceRows,
            long addresses,
            long geocodedAddresses,
            long pendingGeocode,
            long ingestionRuns) {}

    record IngestionRunView(
            Long id,
            String sourceCode,
            String runType,
            String status,
            String startedAt,
            String endedAt,
            Integer totalCount,
            Integer successCount,
            Integer failCount,
            String message) {}

    record PageView<T>(List<T> content, long total, int page, int size) {}
}

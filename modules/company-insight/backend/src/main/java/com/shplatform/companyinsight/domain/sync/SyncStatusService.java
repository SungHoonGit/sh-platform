package com.shplatform.companyinsight.domain.sync;

import java.time.Year;
import java.util.List;

/**
 * 동기화 소스별 미처리 현황과 최근 실행 결과를 조회한다.
 */
public interface SyncStatusService {

    /**
     * 전체 동기화 소스의 미처리/전체 건수와 최근 실행 결과를 조회한다.
     *
     * @return 소스별 동기화 현황 목록
     */
    List<SourceStatus> statuses();

    /**
     * 특정 소스의 미처리 건수를 조회한다.
     *
     * @param sourceCode 출처 코드
     * @return 미처리 건수
     */
    long pendingCount(String sourceCode);

    /**
     * FSC 재무 동기화의 대상 사업연도(전년도)를 반환한다.
     *
     * @return 4자리 사업연도
     */
    static String currentFinanceBizYear() {
        return String.valueOf(Year.now().minusYears(1).getValue());
    }

    record SourceStatus(
            String sourceCode,
            String label,
            long pendingCount,
            long totalCount,
            LastRun lastRun) {}

    record LastRun(
            String runType,
            String status,
            String startedAt,
            String endedAt,
            Integer totalCount,
            Integer successCount,
            Integer failCount,
            String message) {}
}

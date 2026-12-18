package com.shplatform.companyinsight.domain.sync;

import java.util.function.Function;
import java.util.function.Supplier;

/**
 * 외부 데이터 동기화 실행을 ingestion_runs 에 기록한다.
 */
public interface SyncRunService {

    /**
     * 동기화 작업을 실행하고 시작·종료 상태를 기록한다.
     *
     * @param sourceCode 출처 코드(OPENDART, NTS_BIZ_STATUS 등)
     * @param runType 실행 유형(API_SYNC, FILE_IMPORT, GEOCODE, HISTORY_SYNC)
     * @param action 실제 동기화 작업
     * @param counts 결과에서 건수·메시지를 추출하는 함수
     * @param <T> 결과 타입
     * @return 실제 작업 결과
     */
    <T> T execute(String sourceCode, String runType, Supplier<T> action, Function<T, RunCounts> counts);

    record RunCounts(Integer total, Integer success, Integer fail, String message) {}
}

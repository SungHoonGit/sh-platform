package com.shplatform.companyinsight.domain.sync;

/**
 * 전체 동기화 소스를 순차 실행하는 일괄 동기화 작업을 관리한다.
 */
public interface SyncBatchService {

    /**
     * 일괄 동기화를 비동기로 시작한다.
     *
     * @return 시작 직후의 진행 상태
     * @throws IllegalStateException 이미 실행 중인 경우
     */
    BatchStatus start();

    /**
     * 기업 프로필 소스(OpenDART·FSC·NTS·보험·재무)를 비동기로 시작한다.
     *
     * @return 시작 직후의 진행 상태
     * @throws IllegalStateException 이미 실행 중인 경우
     */
    BatchStatus startProfileBackfill();

    /**
     * 전국 NPS 스냅샷 적재와 주소 지오코딩을 비동기로 시작한다.
     *
     * @return 시작 직후의 진행 상태
     * @throws IllegalStateException 이미 실행 중인 경우
     */
    BatchStatus startFullRefresh();

    /**
     * 현재 일괄 동기화 진행 상태를 조회한다.
     *
     * @return 진행 상태
     */
    BatchStatus status();

    record BatchStatus(
            boolean running,
            String currentSource,
            String currentLabel,
            int completedSteps,
            int totalSteps,
            String startedAt,
            String endedAt,
            String message,
            long processed,
            long total,
            String unit,
            String detail) {}
}

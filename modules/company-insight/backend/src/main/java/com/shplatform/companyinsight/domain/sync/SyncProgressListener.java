package com.shplatform.companyinsight.domain.sync;

/**
 * 장시간 실행되는 동기화 작업의 진행 상황을 보고한다.
 */
@FunctionalInterface
public interface SyncProgressListener {

    /**
     * 진행 상황을 보고한다.
     *
     * @param processed 현재까지 처리한 건수
     * @param total 전체 건수(모르면 0)
     * @param detail 현재 단계 상세 메시지
     */
    void update(long processed, long total, String detail);
}

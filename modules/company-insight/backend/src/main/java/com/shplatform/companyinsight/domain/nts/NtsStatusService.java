package com.shplatform.companyinsight.domain.nts;

/**
 * 국세청 사업자등록 상태를 조회해 회사 상태와 스냅샷을 갱신한다.
 */
public interface NtsStatusService {

    /**
     * 사업자등록번호가 있는 회사의 상태를 동기화한다(100건씩 배치 호출).
     *
     * @param limit 최대 회사 수(1~2000)
     * @return 동기화 결과 요약
     */
    SyncResult syncStatus(int limit);

    record SyncResult(int requested, int saved, int unmatched, int failed) {}
}

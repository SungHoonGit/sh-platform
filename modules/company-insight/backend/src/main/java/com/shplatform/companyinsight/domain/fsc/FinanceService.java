package com.shplatform.companyinsight.domain.fsc;

/**
 * 금융위원회 기업 재무정보를 조회해 스냅샷으로 적재한다.
 */
public interface FinanceService {

    /**
     * 법인등록번호가 있는 회사의 요약재무제표를 동기화한다.
     *
     * @param bizYear 사업연도(YYYY)
     * @param limit 최대 회사 수(1~500)
     * @return 동기화 결과 요약
     */
    SyncResult syncFinance(String bizYear, int limit);

    record SyncResult(int companies, int rows, int failed) {}
}

package com.shplatform.companyinsight.domain.kcomwel;

/**
 * 근로복지공단 고용/산재보험 현황정보를 회사별로 적재한다.
 */
public interface EmploymentInsuranceService {

    /**
     * 사업자등록번호가 있는 회사의 고용보험·산재보험 사업장 현황을 동기화한다.
     *
     * @param limit 최대 회사 수(1~200)
     * @return 동기화 결과
     */
    SyncResult sync(int limit);

    record SyncResult(int companies, int rows, int unmatched, int failed) {}
}

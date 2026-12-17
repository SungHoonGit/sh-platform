package com.shplatform.companyinsight.domain.opendart;

/**
 * OpenDART corpCode/company API로 기업 식별정보(사업자번호·법인번호·대표자·설립일)를 보강한다.
 */
public interface OpenDartProfileService {

    /**
     * OpenDART corp_code가 없는 회사를 이름 매칭으로 보강한다.
     *
     * @param limit 최대 회사 수(1~500)
     * @return 동기화 결과
     */
    SyncResult syncProfiles(int limit);

    record SyncResult(int requested, int matched, int updated, int unmatched, int failed) {}
}

package com.shplatform.companyinsight.domain.profile;

/**
 * 금융위원회 기업기본정보로 회사 기본정보(대표자·설립일·법인번호·업종·종업원 수)를 보강한다.
 */
public interface CompanyProfileService {

    /**
     * 기업기본정보 스냅샷이 없는 회사를 대상으로 기업 개요를 조회해 기본정보를 보강한다.
     *
     * @param limit 최대 회사 수(1~200)
     * @return 동기화 결과
     */
    SyncResult syncProfiles(int limit);

    record SyncResult(int requested, int matched, int unmatched, int failed) {}
}

package com.shplatform.companyinsight.domain.region;

/**
 * 회사 주소에 법정동 코드를 부여한다.
 */
public interface LegalCodeMappingService {

    /**
     * 법정동 코드가 없는 주소를 로컬 마스터 파싱으로 매핑하고, 필요하면 도로명주소 API로 보강한다.
     *
     * @param limit 이번 실행에서 처리할 최대 주소 수
     * @param useJuso 로컬 파싱 실패분을 도로명주소 API로 보강할지 여부
     * @return 처리 결과(요청/로컬 매핑/보강 매핑/미매핑 건수)
     */
    MapResult mapPending(int limit, boolean useJuso);

    record MapResult(int requested, int localMatched, int jusoMatched, int unmatched) {}
}

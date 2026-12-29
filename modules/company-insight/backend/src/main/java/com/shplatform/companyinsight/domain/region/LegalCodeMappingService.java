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

    /**
     * 법정동 코드가 없는 주소를 비동기로 전부 매핑한다.
     *
     * @param useJuso 로컬 파싱 실패분을 도로명주소 API로 보강할지 여부
     * @return 시작 직후 상태
     * @throws IllegalStateException 이미 실행 중인 경우
     */
    MappingStatus startMapping(boolean useJuso);

    /**
     * 비동기 매핑 실행 상태를 조회한다.
     *
     * @return 현재 상태
     */
    MappingStatus status();

    record MapResult(int requested, int localMatched, int jusoMatched, int unmatched) {}

    record MappingStatus(boolean running, String startedAt, String finishedAt, MapResult result, String error) {}
}

package com.shplatform.companyinsight.domain.region;

/**
 * 행정표준코드 법정동코드 마스터를 동기화·조회한다.
 */
public interface LegalDistrictService {

    /**
     * 법정동코드 전체 목록을 조회해 마스터 테이블에 upsert한다.
     *
     * @return 동기화 결과(요청 행 수, 저장 행 수, 페이지 수)
     * @throws IllegalStateException 서비스 키 미설정 또는 API 오류 시
     */
    SyncResult syncAll();

    /**
     * 지역주소명 부분일치로 법정동 마스터를 검색한다.
     *
     * @param q 검색어(주소명 일부)
     * @param limit 최대 건수(1~100으로 clamp)
     * @return 검색 결과
     */
    java.util.List<LegalDistrictView> search(String q, int limit);

    record SyncResult(int requested, int saved, int pages) {}

    record LegalDistrictView(String regionCd, String locataddNm, String locallowNm,
                             String locathighCd, Integer locatOrder) {}
}

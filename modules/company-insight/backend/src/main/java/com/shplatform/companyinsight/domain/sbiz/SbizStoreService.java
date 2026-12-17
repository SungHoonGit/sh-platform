package com.shplatform.companyinsight.domain.sbiz;

import java.util.List;

/**
 * 상가(상권)정보를 적재하고 지도용 포인트를 조회한다.
 */
public interface SbizStoreService {

    /**
     * 사각형 영역 내 상가업소를 동기화한다(멱등 upsert).
     *
     * @param swLat 남서 위도
     * @param swLng 남서 경도
     * @param neLat 북동 위도
     * @param neLng 북동 경도
     * @param maxRows 최대 처리 건수(1~5000)
     * @return 동기화 결과 요약
     */
    SyncResult syncArea(double swLat, double swLng, double neLat, double neLng, int maxRows);

    /**
     * 지도 영역 내 상가업소 포인트를 조회한다.
     *
     * @param q 상호명 검색어(선택)
     * @param limit 최대 건수(1~500)
     * @return 지도 포인트 목록
     */
    List<StoreMapPoint> mapPoints(double swLat, double swLng, double neLat, double neLng, String q, int limit);

    record SyncResult(int total, int inserted, int updated, int failed) {}

    record StoreMapPoint(Long id, String bizesId, String name, String categoryMajor, String categoryMinor,
                         String address, Double latitude, Double longitude) {}
}

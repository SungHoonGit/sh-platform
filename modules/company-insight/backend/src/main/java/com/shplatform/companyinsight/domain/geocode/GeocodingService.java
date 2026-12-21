package com.shplatform.companyinsight.domain.geocode;

import com.shplatform.companyinsight.domain.sync.SyncProgressListener;

public interface GeocodingService {

    /**
     * 좌표가 없는 대기 주소를 지오코딩한다(호출당 최대 limit 건).
     *
     * @param limit 최대 처리 건수
     * @return 처리 결과(성공/실패/남은 미변환 건수, 근사 좌표 성공 건수)
     */
    Result geocodePending(int limit);

    /**
     * 좌표가 없는 대기 주소를 지오코딩하며 건별 진행 상황을 보고한다.
     *
     * @param limit 최대 처리 건수
     * @param listener 건별 진행 상황 수신자
     * @return 처리 결과(성공/실패/남은 미변환 건수, 근사 좌표 성공 건수)
     */
    default Result geocodePending(int limit, SyncProgressListener listener) {
        return geocodePending(limit);
    }

    record Result(int processed, int matched, int failed, long remaining, int approximate) {}
}

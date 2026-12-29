package com.shplatform.companyinsight.domain.region;

/**
 * 법정동 단위 지도 집계(region_stats)를 사전 계산한다.
 */
public interface RegionStatsService {

    /**
     * 시도/시군구/읍면동 단위 회사 수와 평균 좌표를 다시 계산해 저장한다.
     *
     * @return 새로 저장된 집계 행 수
     */
    int refresh();
}

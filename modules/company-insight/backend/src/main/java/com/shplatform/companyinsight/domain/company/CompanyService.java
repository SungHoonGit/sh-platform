package com.shplatform.companyinsight.domain.company;

import java.util.List;
import java.util.Map;

public interface CompanyService {

    /**
     * 회사명/사업자등록번호/주소를 기준으로 회사를 검색한다.
     *
     * @param q 검색어(부분일치)
     * @param limit 최대 건수
     * @return 회사 요약 목록
     */
    default List<CompanySummary> search(String q, int limit) {
        return search(q, "ALL", limit);
    }

    /**
     * 검색 유형(ALL/NAME/BIZ_NO/ADDRESS/INDUSTRY)에 따라 회사를 검색한다.
     *
     * @param q 검색어(부분일치)
     * @param type 검색 유형
     * @param limit 최대 건수
     * @return 회사 검색 결과
     */
    List<CompanySummary> search(String q, String type, int limit);

    /**
     * 회사 상세를 조회한다.
     *
     * @param id 회사 ID
     * @return 회사 상세
     */
    CompanyDetail get(Long id);

    /**
     * 지도 영역 내 좌표가 있는 회사를 조회한다.
     *
     * @param swLat 남서쪽 위도
     * @param swLng 남서쪽 경도
     * @param neLat 북동쪽 위도
     * @param neLng 북동쪽 경도
     * @param limit 최대 건수
     * @return 지도 포인트 목록
     */
    List<CompanyMapPoint> mapPoints(double swLat, double swLng, double neLat, double neLng, int limit);

    /**
     * 지도 줌 레벨에 맞는 법정동 단위 클러스터를 집계한다.
     *
     * @param swLat 남서쪽 위도
     * @param swLng 남서쪽 경도
     * @param neLat 북동쪽 위도
     * @param neLng 북동쪽 경도
     * @param zoom 지도 줌 레벨(7 이하 시도, 9~11 시군구, 12 이상 읍면동)
     * @return 지역 클러스터 목록(회사 수, 중심 좌표 포함)
     */
    List<CompanyMapCluster> mapClusters(double swLat, double swLng, double neLat, double neLng, int zoom);

    /**
     * 검색어·유형으로 좌표가 있는 회사를 검색한다(지도 마커용).
     *
     * @param q 검색어(부분일치)
     * @param type 검색 유형
     * @param limit 최대 건수
     * @return 좌표가 있는 회사 목록
     */
    List<CompanyMapPoint> searchMapPoints(String q, String type, int limit);

    record CompanySummary(Long id, String displayName, String bizNo, String companyStatus, String industryName) {}

    record CompanyMapPoint(Long companyId, String displayName, Double latitude, Double longitude, String addressText,
                           String buildingKey, String companyStatus, String industryName, Integer employeeCount) {}

    record CompanyMapCluster(String level, String regionCode, String regionName, long count,
                             Double latitude, Double longitude) {}

    record CompanyAddressView(String addressType, String addressText, String workplaceName, String postalCode,
                              Double latitude, Double longitude, String geocodeSource, boolean primary) {}

    record EmploymentPoint(String referenceYyyymm, Integer employeeCount, Integer subscriberCount,
                           Integer newJoinCount, Integer lostJoinCount, Long monthlyCharge) {}

    record BusinessStatus(String status, String taxType, String taxTypeCd,
                          String endDate, String taxTypeChangeDate, String checkedAt) {}

    record FinancialInfo(String bizYear, String statementType, String baseDate,
                         String collectedAt, Map<String, Object> fields) {}

    record InsuranceCoverage(String insuranceType, String workplaceName, Integer permanentCount,
                             String addressText, String establishedDate, String joinType) {}

    record CompanyDetail(Long id, String displayName, String bizNo, String corpRegNo, String dartCorpCode,
                         String representativeName, String companyStatus, String foundedDate,
                         Integer employeeCount, String industryName,
                         List<CompanyAddressView> addresses,
                         List<EmploymentPoint> employmentTrend,
                         BusinessStatus businessStatus,
                         FinancialInfo financial,
                         List<InsuranceCoverage> insuranceCoverage) {}
}

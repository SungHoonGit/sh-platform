package com.shplatform.companyinsight.domain.company;

import java.util.List;

public interface CompanyService {

    /**
     * 회사명을 기준으로 회사를 검색한다.
     *
     * @param q 검색어(부분일치)
     * @param limit 최대 건수
     * @return 회사 요약 목록
     */
    List<CompanySummary> search(String q, int limit);

    /**
     * 회사 상세를 조회한다.
     *
     * @param id 회사 ID
     * @return 회사 상세
     */
    CompanyDetail get(Long id);

    record CompanySummary(Long id, String displayName, String bizNo, String companyStatus, String industryName) {}
    record CompanyDetail(Long id, String displayName, String bizNo, String corpRegNo, String dartCorpCode,
                         String representativeName, String companyStatus, String foundedDate,
                         Integer employeeCount, String industryName) {}
}

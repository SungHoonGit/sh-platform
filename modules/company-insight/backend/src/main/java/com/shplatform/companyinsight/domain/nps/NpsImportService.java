package com.shplatform.companyinsight.domain.nps;

public interface NpsImportService {

    /**
     * 국민연금 사업장 CSV를 적재한다(멱등).
     *
     * @param filePath 서버 로컬 CSV 경로
     * @param referenceYyyymm 기준년월(yyyyMM)
     * @return 적재 결과 요약
     */
    ImportResult importCsv(String filePath, String referenceYyyymm);

    /**
     * 국민연금 사업장 OpenAPI(odcloud)에서 최신 월별 스냅샷을 조회해 적재한다(멱등).
     *
     * @param maxRows 최대 적재 건수(1~10000)
     * @return 적재 결과 요약
     */
    ImportResult importApi(int maxRows);

    record ImportResult(int total, int inserted, int skipped, int failed) {}
}

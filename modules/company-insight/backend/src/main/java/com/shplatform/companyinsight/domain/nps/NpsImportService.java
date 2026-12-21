package com.shplatform.companyinsight.domain.nps;

import com.shplatform.companyinsight.domain.sync.SyncProgressListener;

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

    /**
     * 회사별 사업자등록번호 필터로 월별 이력(최근 N개월)을 조회해 적재한다(멱등).
     *
     * @param months 조회할 월 수(1~36)
     * @param companyLimit 1회 처리할 회사 수(1~200)
     * @return 적재 결과 요약
     */
    ImportResult importHistory(int months, int companyLimit);

    /**
     * 국민연금 최신 월별 스냅샷 전체를 페이지 단위로 적재한다(멱등).
     *
     * @param maxRows 최대 적재 건수(0 이하이면 전체)
     * @return 적재 결과 요약
     */
    ImportResult importSnapshot(int maxRows);

    /**
     * 국민연금 최신 월별 스냅샷 전체를 페이지 단위로 적재하며 진행 상황을 보고한다.
     *
     * @param maxRows 최대 적재 건수(0 이하이면 전체)
     * @param listener 페이지별 진행 상황 수신자
     * @return 적재 결과 요약
     */
    default ImportResult importSnapshot(int maxRows, SyncProgressListener listener) {
        return importSnapshot(maxRows);
    }

    record ImportResult(int total, int inserted, int skipped, int failed) {}
}

package com.shplatform.companyinsight.domain.registry;

/**
 * 공공 파일데이터를 사업자 레지스트리(businesses/establishments)로 적재한다.
 */
public interface RegistryImportService {

    /**
     * 지정 소스 파일들을 비동기로 적재한다.
     *
     * @param sourceSystem 소스 구분(KCOMWEL_FILE, SBIZ_FILE)
     * @param filePath 파일 또는 디렉터리 경로(디렉터리면 하위 CSV 전부)
     * @return 시작 직후 상태
     * @throws IllegalStateException 이미 실행 중인 경우
     * @throws IllegalArgumentException 소스 구분이 잘못됐거나 파일이 없는 경우
     */
    ImportStatus start(String sourceSystem, String filePath);

    /**
     * 비동기 적재 실행 상태를 조회한다.
     *
     * @return 현재 상태
     */
    ImportStatus status();

    record ImportResult(String sourceSystem, int files, long rows, long saved, long businessesCreated, long skipped) {}

    record ImportStatus(boolean running, String sourceSystem, String startedAt, String finishedAt,
                        ImportResult result, String error,
                        long processedRows, long savedRows, long businessesCreated, long skippedRows,
                        String currentFile) {}
}

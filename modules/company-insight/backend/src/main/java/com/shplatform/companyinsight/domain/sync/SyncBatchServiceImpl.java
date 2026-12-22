package com.shplatform.companyinsight.domain.sync;

import com.shplatform.companyinsight.domain.fsc.FinanceService;
import com.shplatform.companyinsight.domain.geocode.GeocodingService;
import com.shplatform.companyinsight.domain.kcomwel.EmploymentInsuranceService;
import com.shplatform.companyinsight.domain.nps.NpsImportService;
import com.shplatform.companyinsight.domain.nts.NtsStatusService;
import com.shplatform.companyinsight.domain.opendart.OpenDartProfileService;
import com.shplatform.companyinsight.domain.profile.CompanyProfileService;
import jakarta.annotation.PreDestroy;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiFunction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class SyncBatchServiceImpl implements SyncBatchService {

    private static final Logger log = LoggerFactory.getLogger(SyncBatchServiceImpl.class);

    private final SyncStatusService syncStatusService;
    private final SyncRunService syncRunService;
    private final int batchMaxRounds;
    private final List<Step> steps;
    private final List<Step> profileBackfillSteps;
    private final List<Step> fullRefreshSteps;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final ExecutorService executor;
    private volatile BatchStatus state;

    public SyncBatchServiceImpl(
            OpenDartProfileService openDartProfileService,
            CompanyProfileService companyProfileService,
            NtsStatusService ntsStatusService,
            EmploymentInsuranceService employmentInsuranceService,
            FinanceService financeService,
            GeocodingService geocodingService,
            NpsImportService npsImportService,
            SyncStatusService syncStatusService,
            SyncRunService syncRunService,
            @Value("${company-insight.sync.opendart-limit:200}") int openDartLimit,
            @Value("${company-insight.sync.profile-limit:100}") int profileLimit,
            @Value("${company-insight.sync.nts-limit:2000}") int ntsLimit,
            @Value("${company-insight.sync.employment-insurance-limit:200}") int employmentLimit,
            @Value("${company-insight.sync.finance-limit:100}") int financeLimit,
            @Value("${company-insight.sync.geocode-limit:200}") int geocodeLimit,
            @Value("${company-insight.sync.nps-history-months:12}") int npsHistoryMonths,
            @Value("${company-insight.sync.nps-history-limit:100}") int npsHistoryLimit,
            @Value("${company-insight.sync.batch-max-rounds:200}") int batchMaxRounds) {
        this.syncStatusService = syncStatusService;
        this.syncRunService = syncRunService;
        this.batchMaxRounds = Math.max(1, batchMaxRounds);
        this.steps = List.of(
                new Step("OPENDART", "OpenDART 기업정보", "API_SYNC", openDartLimit, false,
                        (limit, progress) -> {
                            var r = openDartProfileService.syncProfiles(limit);
                            return new ChunkResult(r.requested(), r.updated(), r.failed(),
                                    "matched=" + r.matched() + ", unmatched=" + r.unmatched());
                        }),
                new Step("FSC_CORP_BASIC", "FSC 기업기본정보", "API_SYNC", profileLimit, false,
                        (limit, progress) -> {
                            var r = companyProfileService.syncProfiles(limit);
                            return new ChunkResult(r.requested(), r.matched(), r.failed(),
                                    "unmatched=" + r.unmatched());
                        }),
                new Step("NTS_BIZ_STATUS", "국세청 사업자상태", "API_SYNC", ntsLimit, false,
                        (limit, progress) -> {
                            var r = ntsStatusService.syncStatus(limit);
                            return new ChunkResult(r.requested(), r.saved(), r.failed(),
                                    "unmatched=" + r.unmatched());
                        }),
                new Step("KCOMWEL", "고용/산재보험", "API_SYNC", employmentLimit, false,
                        (limit, progress) -> {
                            var r = employmentInsuranceService.sync(limit);
                            return new ChunkResult(r.companies(), r.rows(), r.failed(),
                                    "unmatched=" + r.unmatched());
                        }),
                new Step("FSC_FINANCE", "FSC 재무제표", "API_SYNC", financeLimit, false,
                        (limit, progress) -> {
                            String bizYear = SyncStatusService.currentFinanceBizYear();
                            var r = financeService.syncFinance(bizYear, limit);
                            return new ChunkResult(r.companies(), r.rows(), r.failed(),
                                    "bizYear=" + bizYear);
                        }),
                new Step("NAVER_GEOCODING", "주소 지오코딩", "GEOCODE", geocodeLimit, false,
                        (limit, progress) -> {
                            var r = geocodingService.geocodePending(limit, progress);
                            return new ChunkResult(r.processed(), r.matched(), r.failed(),
                                    "remaining=" + r.remaining() + ", approximate=" + r.approximate());
                        }),
                new Step("NPS_OPENAPI", "NPS 월별 이력", "HISTORY_SYNC", npsHistoryLimit, false,
                        (limit, progress) -> {
                            var r = npsImportService.importHistory(npsHistoryMonths, limit);
                            return new ChunkResult(r.total(), r.inserted(), r.failed(),
                                    "months=" + npsHistoryMonths + ", skipped=" + r.skipped());
                        }));
        this.profileBackfillSteps = steps.stream()
                .filter(step -> !"NAVER_GEOCODING".equals(step.sourceCode())
                        && !"NPS_OPENAPI".equals(step.sourceCode()))
                .toList();
        this.fullRefreshSteps = List.of(
                new Step("NPS_OPENAPI", "NPS 전국 스냅샷", "API_SYNC", 1, true,
                        (limit, progress) -> {
                            var r = npsImportService.importSnapshot(0, progress);
                            return new ChunkResult(r.total(), r.inserted(), r.failed(),
                                    "skipped=" + r.skipped());
                        }),
                new Step("NAVER_GEOCODING", "주소 지오코딩", "GEOCODE", geocodeLimit, false,
                        (limit, progress) -> {
                            var r = geocodingService.geocodePending(limit, progress);
                            return new ChunkResult(r.processed(), r.matched(), r.failed(),
                                    "remaining=" + r.remaining() + ", approximate=" + r.approximate());
                        }));
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, "company-insight-sync-batch");
            thread.setDaemon(true);
            return thread;
        });
        this.state = new BatchStatus(false, null, null, 0, steps.size(), null, null, "대기 중",
                0, 0, "건", null);
    }

    @Override
    public BatchStatus start() {
        return start(steps, "일괄 동기화");
    }

    @Override
    public BatchStatus startProfileBackfill() {
        return start(profileBackfillSteps, "프로필 백필");
    }

    @Override
    public BatchStatus startFullRefresh() {
        return start(fullRefreshSteps, "전국 새로고침");
    }

    private BatchStatus start(List<Step> runSteps, String label) {
        if (!running.compareAndSet(false, true)) {
            throw new IllegalStateException("일괄 동기화가 이미 실행 중입니다.");
        }
        BatchStatus initial = new BatchStatus(true, null, null, 0, runSteps.size(),
                format(LocalDateTime.now()), null, label + " 준비 중", 0, 0, "건", null);
        state = initial;
        try {
            executor.submit(() -> runBatch(runSteps, label));
        } catch (RuntimeException ex) {
            running.set(false);
            state = new BatchStatus(false, null, null, 0, runSteps.size(),
                    initial.startedAt(), format(LocalDateTime.now()), label + " 시작 실패: " + ex.getMessage(),
                    0, 0, "건", null);
            throw ex;
        }
        return initial;
    }

    @Override
    public BatchStatus status() {
        return state;
    }

    void runBatch() {
        runBatch(steps, "일괄 동기화");
    }

    private void runBatch(List<Step> runSteps, String label) {
        LocalDateTime started = LocalDateTime.now();
        int totalSteps = runSteps.size();
        int completed = 0;
        int failedStages = 0;
        try {
            for (Step step : runSteps) {
                state = new BatchStatus(true, step.sourceCode(), step.label(), completed, totalSteps,
                        format(started), null, "실행 중: " + step.label(), 0, 0, "건", null);
                try {
                    if (step.singleRun()) {
                        runSingle(step, completed, totalSteps, started);
                    } else if (step.chunkLimit() > 0) {
                        runStage(step, completed, totalSteps, started);
                    }
                } catch (RuntimeException ex) {
                    failedStages++;
                    log.warn("batch stage failed source={}: {}", step.sourceCode(), ex.toString());
                }
                completed++;
            }
            state = new BatchStatus(false, null, null, completed, totalSteps,
                    format(started), format(LocalDateTime.now()),
                    failedStages > 0 ? label + " 완료 (실패 " + failedStages + "단계)" : label + " 완료",
                    0, 0, "건", null);
        } catch (RuntimeException ex) {
            state = new BatchStatus(false, null, null, completed, totalSteps,
                    format(started), format(LocalDateTime.now()), label + " 오류: " + ex.getMessage(),
                    0, 0, "건", null);
            log.warn("batch sync failed: {}", ex.toString());
        } finally {
            running.set(false);
        }
    }

    private void runSingle(Step step, int completed, int totalSteps, LocalDateTime started) {
        SyncProgressListener listener = (processed, total, detail) ->
                updateState(step, completed, totalSteps, started, processed, total, detail);
        syncRunService.execute(step.sourceCode(), step.runType(),
                () -> step.action().apply(1, listener),
                r -> new SyncRunService.RunCounts(r.total(), r.success(), r.fail(), r.detail()));
    }

    private void runStage(Step step, int completed, int totalSteps, LocalDateTime started) {
        syncRunService.execute(step.sourceCode(), step.runType(),
                () -> executeChunks(step, completed, totalSteps, started),
                r -> new SyncRunService.RunCounts(r.total(), r.success(), r.fail(), r.message()));
    }

    private StageResult executeChunks(Step step, int completed, int totalSteps, LocalDateTime started) {
        long pending = syncStatusService.pendingCount(step.sourceCode());
        long initialPending = pending;
        int rounds = 0;
        int total = 0;
        int success = 0;
        int fail = 0;
        String detail = null;
        updateState(step, completed, totalSteps, started, 0, initialPending, "remaining=" + pending);
        for (int round = 0; round < batchMaxRounds && pending > 0; round++) {
            int chunkLimit = (int) Math.min(step.chunkLimit(), pending);
            if (chunkLimit <= 0) break;
            final long baseProcessed = total;
            SyncProgressListener listener = (processed, reportedTotal, reportedDetail) ->
                    updateState(step, completed, totalSteps, started,
                            baseProcessed + processed,
                            reportedTotal > 0 ? reportedTotal : initialPending,
                            reportedDetail);
            ChunkResult result = step.action().apply(chunkLimit, listener);
            rounds++;
            total += result.total();
            success += result.success();
            fail += result.fail();
            detail = result.detail();
            updateState(step, completed, totalSteps, started, total, initialPending, detail);
            long after = syncStatusService.pendingCount(step.sourceCode());
            if (after >= pending) {
                pending = after;
                break;
            }
            pending = after;
        }
        String message = "rounds=" + rounds + ", pending=" + pending;
        if (detail != null && !detail.isBlank()) {
            message += ", " + detail;
        }
        return new StageResult(total, success, fail, message);
    }

    private void updateState(Step step, int completed, int totalSteps, LocalDateTime started,
                             long processed, long total, String detail) {
        state = new BatchStatus(true, step.sourceCode(), step.label(), completed, totalSteps,
                format(started), null, "실행 중: " + step.label(),
                Math.max(0, processed), Math.max(0, total), "건", detail);
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }

    private String format(LocalDateTime value) {
        return value == null ? null : value.toString();
    }

    private record Step(String sourceCode, String label, String runType, int chunkLimit,
                        boolean singleRun, BiFunction<Integer, SyncProgressListener, ChunkResult> action) {}

    private record ChunkResult(int total, int success, int fail, String detail) {}

    private record StageResult(int total, int success, int fail, String message) {}
}

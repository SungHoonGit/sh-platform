package com.shplatform.companyinsight.domain.sync;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shplatform.companyinsight.domain.fsc.FinanceService;
import com.shplatform.companyinsight.domain.geocode.GeocodingService;
import com.shplatform.companyinsight.domain.kcomwel.EmploymentInsuranceService;
import com.shplatform.companyinsight.domain.nps.NpsImportService;
import com.shplatform.companyinsight.domain.nts.NtsStatusService;
import com.shplatform.companyinsight.domain.opendart.OpenDartProfileService;
import com.shplatform.companyinsight.domain.profile.CompanyProfileService;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class SyncBatchServiceImplTest {

    private final OpenDartProfileService openDart = mock(OpenDartProfileService.class);
    private final CompanyProfileService profile = mock(CompanyProfileService.class);
    private final NtsStatusService nts = mock(NtsStatusService.class);
    private final EmploymentInsuranceService insurance = mock(EmploymentInsuranceService.class);
    private final FinanceService finance = mock(FinanceService.class);
    private final GeocodingService geocode = mock(GeocodingService.class);
    private final NpsImportService nps = mock(NpsImportService.class);
    private final SyncStatusService statuses = mock(SyncStatusService.class);
    private final SyncRunService runs = mock(SyncRunService.class);

    @Test
    void runBatchProcessesPendingChunksAndCompletesAllSteps() {
        when(statuses.pendingCount("OPENDART")).thenReturn(2L, 0L);
        when(openDart.syncProfiles(2)).thenReturn(new OpenDartProfileService.SyncResult(2, 2, 2, 0, 0));
        stubRuns();

        SyncBatchServiceImpl service = service(10, 5);
        service.runBatch();

        verify(openDart).syncProfiles(2);
        verify(profile, never()).syncProfiles(anyInt());
        verify(nts, never()).syncStatus(anyInt());
        verify(insurance, never()).sync(anyInt());
        verify(finance, never()).syncFinance(anyString(), anyInt());
        verify(geocode, never()).geocodePending(anyInt());
        verify(nps, never()).importHistory(anyInt(), anyInt());
        verify(runs, times(7)).execute(anyString(), anyString(), any(), any());
        assertThat(service.status().running()).isFalse();
        assertThat(service.status().completedSteps()).isEqualTo(7);
        assertThat(service.status().totalSteps()).isEqualTo(7);
        assertThat(service.status().message()).isEqualTo("일괄 동기화 완료");
    }

    @Test
    void runBatchStopsStageWhenPendingDoesNotDecrease() {
        when(statuses.pendingCount("NTS_BIZ_STATUS")).thenReturn(5L);
        when(nts.syncStatus(5)).thenReturn(new NtsStatusService.SyncResult(5, 0, 0, 5));
        stubRuns();

        SyncBatchServiceImpl service = service(10, 5);
        service.runBatch();

        verify(nts, times(1)).syncStatus(5);
        verify(statuses, times(2)).pendingCount("NTS_BIZ_STATUS");
    }

    @Test
    void startRunsAsyncAndRejectsConcurrentStart() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        when(statuses.pendingCount("OPENDART")).thenAnswer(inv -> {
            entered.countDown();
            release.await(5, TimeUnit.SECONDS);
            return 0L;
        });
        stubRuns();

        SyncBatchServiceImpl service = service(10, 5);
        SyncBatchService.BatchStatus started = service.start();

        assertThat(started.running()).isTrue();
        assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();
        assertThatThrownBy(service::start).isInstanceOf(IllegalStateException.class);
        release.countDown();

        long deadline = System.currentTimeMillis() + 5000;
        while (service.status().running() && System.currentTimeMillis() < deadline) {
            Thread.sleep(10);
        }
        assertThat(service.status().running()).isFalse();
        assertThat(service.status().completedSteps()).isEqualTo(7);
    }

    @Test
    void fullRefreshImportsSnapshotAndRunsGeocode() throws Exception {
        when(nps.importSnapshot(0)).thenReturn(new NpsImportService.ImportResult(10, 8, 2, 0));
        when(statuses.pendingCount("NAVER_GEOCODING")).thenReturn(0L);
        stubRuns();

        SyncBatchServiceImpl service = service(10, 5);
        SyncBatchService.BatchStatus started = service.startFullRefresh();

        assertThat(started.running()).isTrue();
        long deadline = System.currentTimeMillis() + 5000;
        while (service.status().running() && System.currentTimeMillis() < deadline) {
            Thread.sleep(10);
        }
        assertThat(service.status().running()).isFalse();
        assertThat(service.status().completedSteps()).isEqualTo(2);
        assertThat(service.status().totalSteps()).isEqualTo(2);
        verify(nps).importSnapshot(0);
        verify(runs, times(2)).execute(anyString(), anyString(), any(), any());
    }

    @Test
    void profileBackfillSkipsGeocodeAndNpsHistory() throws Exception {
        stubRuns();

        SyncBatchServiceImpl service = service(10, 5);
        SyncBatchService.BatchStatus started = service.startProfileBackfill();

        assertThat(started.running()).isTrue();
        long deadline = System.currentTimeMillis() + 5000;
        while (service.status().running() && System.currentTimeMillis() < deadline) {
            Thread.sleep(10);
        }
        assertThat(service.status().running()).isFalse();
        assertThat(service.status().completedSteps()).isEqualTo(5);
        assertThat(service.status().totalSteps()).isEqualTo(5);
        verify(geocode, never()).geocodePending(anyInt());
        verify(nps, never()).importHistory(anyInt(), anyInt());
        verify(runs, times(5)).execute(anyString(), anyString(), any(), any());
    }

    private void stubRuns() {
        when(runs.execute(anyString(), anyString(), any(), any())).thenAnswer(inv -> {
            Supplier<?> action = inv.getArgument(2);
            return action.get();
        });
    }

    private SyncBatchServiceImpl service(int chunkLimit, int maxRounds) {
        return new SyncBatchServiceImpl(openDart, profile, nts, insurance, finance, geocode, nps,
                statuses, runs, chunkLimit, chunkLimit, chunkLimit, chunkLimit, chunkLimit, chunkLimit,
                12, chunkLimit, maxRounds);
    }
}

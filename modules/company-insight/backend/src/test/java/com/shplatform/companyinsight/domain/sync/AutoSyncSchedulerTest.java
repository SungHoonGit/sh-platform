package com.shplatform.companyinsight.domain.sync;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shplatform.companyinsight.domain.profile.CompanyProfileService;
import com.shplatform.companyinsight.domain.fsc.FinanceService;
import com.shplatform.companyinsight.domain.geocode.GeocodingService;
import com.shplatform.companyinsight.domain.kcomwel.EmploymentInsuranceService;
import com.shplatform.companyinsight.domain.nps.NpsImportService;
import com.shplatform.companyinsight.domain.nts.NtsStatusService;
import com.shplatform.companyinsight.domain.opendart.OpenDartProfileService;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class AutoSyncSchedulerTest {

    @Test
    void runDailyRunsAllStagesAndSwallowsStageFailure() {
        OpenDartProfileService openDart = mock(OpenDartProfileService.class);
        CompanyProfileService profile = mock(CompanyProfileService.class);
        NtsStatusService nts = mock(NtsStatusService.class);
        EmploymentInsuranceService insurance = mock(EmploymentInsuranceService.class);
        FinanceService finance = mock(FinanceService.class);
        GeocodingService geocode = mock(GeocodingService.class);
        NpsImportService nps = mock(NpsImportService.class);
        SyncRunService syncRuns = mock(SyncRunService.class);
        when(syncRuns.execute(anyString(), anyString(), any(), any())).thenAnswer(inv -> {
            Supplier<SyncRunService.RunCounts> action = inv.getArgument(2);
            return action.get();
        });
        doThrow(new IllegalStateException("API error")).when(profile).syncProfiles(anyInt());
        AutoSyncScheduler scheduler = new AutoSyncScheduler(
                openDart, profile, nts, insurance, finance, geocode, nps, syncRuns,
                200, 100, 2000, 200, 100, 200, 12, 100);

        scheduler.runDaily();

        verify(openDart).syncProfiles(200);
        verify(profile).syncProfiles(100);
        verify(nts).syncStatus(2000);
        verify(insurance).sync(200);
        verify(finance).syncFinance(anyString(), anyInt());
        verify(geocode).geocodePending(200);
        verify(nps).importHistory(12, 100);
    }
}

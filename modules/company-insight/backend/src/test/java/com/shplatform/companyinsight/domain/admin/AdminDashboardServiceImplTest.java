package com.shplatform.companyinsight.domain.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.shplatform.companyinsight.domain.sync.SyncStatusService;
import com.shplatform.companyinsight.infrastructure.address.CompanyAddressRepository;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import com.shplatform.companyinsight.infrastructure.ingestion.IngestionRunRepository;
import com.shplatform.companyinsight.infrastructure.kcomwel.EmploymentInsuranceRepository;
import com.shplatform.companyinsight.infrastructure.nps.NpsWorkplaceMonthlyRepository;
import com.shplatform.companyinsight.infrastructure.snapshot.SourceSnapshotRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class AdminDashboardServiceImplTest {

    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private CompanyAddressRepository addressRepository;
    @Mock
    private NpsWorkplaceMonthlyRepository npsRepository;
    @Mock
    private SourceSnapshotRepository snapshotRepository;
    @Mock
    private EmploymentInsuranceRepository insuranceRepository;
    @Mock
    private IngestionRunRepository runRepository;
    @Mock
    private SyncStatusService syncStatusService;

    @InjectMocks
    private AdminDashboardServiceImpl service;

    @Test
    void dashboardAggregatesCountsAndSnapshots() {
        when(companyRepository.count()).thenReturn(908L);
        when(companyRepository.countWithTenDigitBizNo()).thenReturn(288L);
        when(companyRepository.countWithCorpRegNo()).thenReturn(288L);
        when(companyRepository.countWithDartCorpCode()).thenReturn(288L);
        when(companyRepository.countWithRepresentative()).thenReturn(288L);
        when(npsRepository.count()).thenReturn(9785L);
        when(npsRepository.countDistinctCompanies()).thenReturn(908L);
        when(npsRepository.countDistinctMonths()).thenReturn(1L);
        when(npsRepository.findLatestReferenceYyyymm()).thenReturn("202610");
        when(snapshotRepository.countGroupBySourceCode()).thenReturn(List.<Object[]>of(
                new Object[] {"NTS_BIZ_STATUS", 288L},
                new Object[] {"FSC_CORP_BASIC", 10L},
                new Object[] {"FSC_FINANCE", 53L},
                new Object[] {"OPENDART", 288L}));
        when(insuranceRepository.count()).thenReturn(0L);
        when(addressRepository.count()).thenReturn(8530L);
        when(addressRepository.countGeocoded()).thenReturn(0L);
        when(addressRepository.countPendingGeocode()).thenReturn(8530L);
        when(runRepository.count()).thenReturn(3L);
        when(runRepository.findTop20ByOrderByStartedAtDescIdDesc()).thenReturn(List.of());
        SyncStatusService.SourceStatus status = new SyncStatusService.SourceStatus(
                "OPENDART", "OpenDART 기업정보", 12L, 100L, null);
        when(syncStatusService.statuses()).thenReturn(List.of(status));

        AdminDashboardService.DashboardResponse response = service.dashboard();

        assertThat(response.summary().companies()).isEqualTo(908);
        assertThat(response.summary().ntsSnapshots()).isEqualTo(288);
        assertThat(response.summary().fscProfileSnapshots()).isEqualTo(10);
        assertThat(response.summary().npsLatestMonth()).isEqualTo("202610");
        assertThat(response.summary().pendingGeocode()).isEqualTo(8530);
        assertThat(response.syncStatuses()).containsExactly(status);
        assertThat(response.recentRuns()).isEmpty();
    }

    @Test
    void runsNormalizesFiltersAndPages() {
        when(runRepository.search(eq("OPENDART"), eq("SUCCESS"), eq("match"), any()))
                .thenReturn(new PageImpl<>(List.of()));

        AdminDashboardService.PageView<AdminDashboardService.IngestionRunView> result =
                service.runs(" opendart ", " success ", " match ", 2, 500);

        assertThat(result.page()).isEqualTo(2);
        assertThat(result.size()).isEqualTo(100);
        assertThat(result.total()).isZero();
        org.mockito.Mockito.verify(runRepository).search("OPENDART", "SUCCESS", "match", PageRequest.of(2, 100));
    }
}

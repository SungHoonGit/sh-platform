package com.shplatform.companyinsight.domain.sync;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.shplatform.companyinsight.infrastructure.address.CompanyAddressRepository;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import com.shplatform.companyinsight.infrastructure.ingestion.IngestionRunEntity;
import com.shplatform.companyinsight.infrastructure.ingestion.IngestionRunRepository;
import com.shplatform.companyinsight.infrastructure.nps.NpsWorkplaceMonthlyRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SyncStatusServiceImplTest {

    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private CompanyAddressRepository addressRepository;
    @Mock
    private NpsWorkplaceMonthlyRepository npsRepository;
    @Mock
    private IngestionRunRepository runRepository;

    @Test
    void statusesExposePendingTotalsAndLastRun() {
        when(companyRepository.countOpenDartCandidates()).thenReturn(5L);
        when(companyRepository.countProfileCandidates()).thenReturn(6L);
        when(companyRepository.countNtsCandidates()).thenReturn(7L);
        when(companyRepository.countInsuranceCandidates()).thenReturn(8L);
        when(companyRepository.countFinanceCandidates(SyncStatusService.currentFinanceBizYear()))
                .thenReturn(9L);
        when(addressRepository.countPendingGeocode()).thenReturn(10L);
        when(npsRepository.countHistoryCandidates(12)).thenReturn(11L);
        when(companyRepository.count()).thenReturn(100L);
        when(companyRepository.countWithTenDigitBizNo()).thenReturn(50L);
        when(companyRepository.countWithCorpRegNo()).thenReturn(40L);
        when(addressRepository.count()).thenReturn(200L);
        when(npsRepository.countHistoryTargets()).thenReturn(60L);

        IngestionRunEntity run = new IngestionRunEntity();
        run.setRunType("API_SYNC");
        run.setStatus("SUCCESS");
        run.setStartedAt(LocalDateTime.of(2026, 12, 21, 3, 0));
        run.setEndedAt(LocalDateTime.of(2026, 12, 21, 3, 1));
        run.setTotalCount(10);
        run.setSuccessCount(10);
        run.setFailCount(0);
        run.setMessage("matched=10");
        when(runRepository.findFirstBySourceCodeAndRunTypeOrderByStartedAtDescIdDesc(
                anyString(), anyString()))
                .thenAnswer(inv -> "OPENDART".equals(inv.getArgument(0))
                        ? Optional.of(run) : Optional.empty());

        SyncStatusServiceImpl service = new SyncStatusServiceImpl(
                companyRepository, addressRepository, npsRepository, runRepository, 12);

        List<SyncStatusService.SourceStatus> statuses = service.statuses();

        assertThat(statuses).hasSize(7);
        SyncStatusService.SourceStatus first = statuses.get(0);
        assertThat(first.sourceCode()).isEqualTo("OPENDART");
        assertThat(first.pendingCount()).isEqualTo(5);
        assertThat(first.totalCount()).isEqualTo(100);
        assertThat(first.lastRun()).isNotNull();
        assertThat(first.lastRun().status()).isEqualTo("SUCCESS");
        assertThat(first.lastRun().message()).isEqualTo("matched=10");
        assertThat(statuses.get(1).pendingCount()).isEqualTo(6);
        assertThat(statuses.get(2).pendingCount()).isEqualTo(7);
        assertThat(statuses.get(3).pendingCount()).isEqualTo(8);
        assertThat(statuses.get(4).pendingCount()).isEqualTo(9);
        assertThat(statuses.get(5).pendingCount()).isEqualTo(10);
        assertThat(statuses.get(6).pendingCount()).isEqualTo(11);
        assertThat(statuses.get(6).lastRun()).isNull();
    }

    @Test
    void pendingCountReturnsZeroForUnknownSource() {
        SyncStatusServiceImpl service = new SyncStatusServiceImpl(
                companyRepository, addressRepository, npsRepository, runRepository, 12);

        assertThat(service.pendingCount("UNKNOWN")).isZero();
    }
}

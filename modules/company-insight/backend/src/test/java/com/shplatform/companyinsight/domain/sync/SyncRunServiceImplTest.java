package com.shplatform.companyinsight.domain.sync;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shplatform.companyinsight.infrastructure.ingestion.IngestionRunEntity;
import com.shplatform.companyinsight.infrastructure.ingestion.IngestionRunRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SyncRunServiceImplTest {

    @Mock
    private IngestionRunRepository repository;

    @InjectMocks
    private SyncRunServiceImpl service;

    @Test
    void executeRecordsSuccessWithCounts() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        String result = service.execute("OPENDART", "API_SYNC", () -> "ok",
                r -> new SyncRunService.RunCounts(10, 8, 0, "matched=8"));

        assertThat(result).isEqualTo("ok");
        IngestionRunEntity run = lastSaved();
        assertThat(run.getStatus()).isEqualTo("SUCCESS");
        assertThat(run.getTotalCount()).isEqualTo(10);
        assertThat(run.getSuccessCount()).isEqualTo(8);
        assertThat(run.getFailCount()).isEqualTo(0);
        assertThat(run.getMessage()).isEqualTo("matched=8");
        assertThat(run.getStartedAt()).isNotNull();
        assertThat(run.getEndedAt()).isNotNull();
    }

    @Test
    void executeRecordsPartialWhenFailuresWithSuccesses() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.execute("NTS_BIZ_STATUS", "API_SYNC", () -> "ok",
                r -> new SyncRunService.RunCounts(10, 8, 2, "unmatched=2"));

        assertThat(lastSaved().getStatus()).isEqualTo("PARTIAL");
    }

    @Test
    void executeRecordsFailedAndRethrowsOnError() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> service.execute("KCOMWEL", "API_SYNC", () -> {
            throw new IllegalStateException("API error");
        }, r -> new SyncRunService.RunCounts(10, 0, 0, ""))).isInstanceOf(IllegalStateException.class);

        IngestionRunEntity run = lastSaved();
        assertThat(run.getStatus()).isEqualTo("FAILED");
        assertThat(run.getMessage()).contains("API error");
        assertThat(run.getEndedAt()).isNotNull();
    }

    private IngestionRunEntity lastSaved() {
        ArgumentCaptor<IngestionRunEntity> captor = ArgumentCaptor.forClass(IngestionRunEntity.class);
        verify(repository, times(2)).save(captor.capture());
        return captor.getAllValues().get(1);
    }
}

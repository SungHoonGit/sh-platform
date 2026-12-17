package com.shplatform.companyinsight.domain.fsc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shplatform.companyinsight.infrastructure.company.CompanyEntity;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import com.shplatform.companyinsight.infrastructure.fsc.FscFinanceClient;
import com.shplatform.companyinsight.infrastructure.snapshot.SourceSnapshotWriter;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class FinanceServiceImplTest {

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private FscFinanceClient client;

    @Mock
    private SourceSnapshotWriter snapshotWriter;

    @InjectMocks
    private FinanceServiceImpl service;

    @Test
    void syncFinanceSavesSnapshotRows() {
        CompanyEntity company = new CompanyEntity();
        company.setCorpRegNo("1746110000741");
        when(companyRepository.findByCorpRegNoIsNotNullOrderByIdAsc(any(PageRequest.class)))
                .thenReturn(List.of(company));
        when(client.fetchSummary("1746110000741", "2025")).thenReturn(new FscFinanceClient.FetchResult(1,
                List.of(new FscFinanceClient.Row("1746110000741-2025-20251231-110", "{\"crno\":\"1746110000741\"}"))));

        FinanceService.SyncResult result = service.syncFinance("2025", 10);

        assertThat(result).isEqualTo(new FinanceService.SyncResult(1, 1, 0));
        verify(snapshotWriter).save(isNull(), eq("FSC_FINANCE"), eq("1746110000741-2025-20251231-110"),
                any(String.class));
    }

    @Test
    void syncFinanceRejectsInvalidYear() {
        assertThatThrownBy(() -> service.syncFinance("25", 10))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

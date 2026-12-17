package com.shplatform.companyinsight.domain.nts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shplatform.companyinsight.infrastructure.company.CompanyEntity;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import com.shplatform.companyinsight.infrastructure.nts.NtsBusinessClient;
import com.shplatform.companyinsight.infrastructure.snapshot.SourceSnapshotWriter;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class NtsStatusServiceImplTest {

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private NtsBusinessClient client;

    @Mock
    private SourceSnapshotWriter snapshotWriter;

    @InjectMocks
    private NtsStatusServiceImpl service;

    @Test
    void syncStatusUpdatesCompanyStatusAndSnapshot() {
        CompanyEntity company = new CompanyEntity();
        company.setBizNo("1208800767");
        when(companyRepository.findByBizNoIsNotNullOrderByIdAsc(any(PageRequest.class)))
                .thenReturn(List.of(company));
        when(client.fetchStatus(List.of("1208800767"))).thenReturn(List.of(new NtsBusinessClient.StatusRow(
                "1208800767", "폐업자", "03", "부가가치세 일반과세자", "01",
                "20250101", "", "", "N", "해당없음", "99", "{\"b_stt_cd\":\"03\"}")));

        NtsStatusService.SyncResult result = service.syncStatus(10);

        assertThat(result).isEqualTo(new NtsStatusService.SyncResult(1, 1, 0, 0));
        assertThat(company.getCompanyStatus()).isEqualTo("CLOSED");
        verify(snapshotWriter).save(isNull(), eq("NTS_BIZ_STATUS"), eq("1208800767"), anyString());
        verify(companyRepository).save(company);
    }

    @Test
    void syncStatusCountsChunkFailure() {
        CompanyEntity company = new CompanyEntity();
        company.setBizNo("1208800767");
        when(companyRepository.findByBizNoIsNotNullOrderByIdAsc(any(PageRequest.class)))
                .thenReturn(List.of(company));
        when(client.fetchStatus(any())).thenThrow(new IllegalStateException("OpenAPI HTTP 500"));

        NtsStatusService.SyncResult result = service.syncStatus(10);

        assertThat(result).isEqualTo(new NtsStatusService.SyncResult(1, 0, 0, 1));
        assertThat(company.getCompanyStatus()).isNull();
    }
}

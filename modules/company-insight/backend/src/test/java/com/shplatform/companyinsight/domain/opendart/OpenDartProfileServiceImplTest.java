package com.shplatform.companyinsight.domain.opendart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shplatform.companyinsight.infrastructure.company.CompanyEntity;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import com.shplatform.companyinsight.infrastructure.opendart.OpenDartClient;
import com.shplatform.companyinsight.infrastructure.snapshot.SourceSnapshotWriter;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class OpenDartProfileServiceImplTest {

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private OpenDartClient client;

    @Mock
    private SourceSnapshotWriter snapshotWriter;

    @InjectMocks
    private OpenDartProfileServiceImpl service;

    @Test
    void syncAppliesMatchedCompanyFromOpenDart() {
        CompanyEntity company = mock(CompanyEntity.class);
        when(company.getId()).thenReturn(1L);
        when(company.getDisplayName()).thenReturn("주식회사 테스트");
        when(companyRepository.findOpenDartCandidates(PageRequest.of(0, 10))).thenReturn(List.of(company));
        OpenDartClient.CorpCodeEntry entry =
                new OpenDartClient.CorpCodeEntry("00126380", "테스트", "123456", "20260101");
        when(client.findCorpCodes(Set.of("테스트"))).thenReturn(List.of(entry));
        OpenDartClient.CompanyInfo info = new OpenDartClient.CompanyInfo(
                "00126380", "테스트", "123456", "홍길동", "Y", "1301110006246", "1248100998",
                "서울", "264", "19690113", "{\"corp_code\":\"00126380\"}");
        when(client.fetchCompany("00126380")).thenReturn(info);

        OpenDartProfileService.SyncResult result = service.syncProfiles(10);

        assertThat(result).isEqualTo(new OpenDartProfileService.SyncResult(1, 1, 1, 0, 0));
        verify(company).setBizNo("1248100998");
        verify(company).setCorpRegNo("1301110006246");
        verify(company).setRepresentativeName("홍길동");
        verify(company).setFoundedDate(LocalDate.of(1969, 1, 13));
        verify(company).setDartCorpCode("00126380");
        verify(companyRepository).save(company);
        verify(snapshotWriter).save(1L, "OPENDART", "00126380", info.rawJson());
    }

    @Test
    void syncCountsUnmatchedWhenNameNotFound() {
        CompanyEntity company = mock(CompanyEntity.class);
        when(company.getId()).thenReturn(2L);
        when(company.getDisplayName()).thenReturn("없는회사");
        when(companyRepository.findOpenDartCandidates(PageRequest.of(0, 10))).thenReturn(List.of(company));
        when(client.findCorpCodes(Set.of("없는회사"))).thenReturn(List.of());

        OpenDartProfileService.SyncResult result = service.syncProfiles(10);

        assertThat(result).isEqualTo(new OpenDartProfileService.SyncResult(1, 0, 0, 1, 0));
        verify(companyRepository, never()).save(any());
        verify(snapshotWriter).save(2L, "OPENDART_UNMATCHED", "2", "{}");
    }

    @Test
    void syncCountsFailedWhenCompanyFetchFails() {
        CompanyEntity company = mock(CompanyEntity.class);
        when(company.getId()).thenReturn(3L);
        when(company.getDisplayName()).thenReturn("테스트");
        when(companyRepository.findOpenDartCandidates(PageRequest.of(0, 10))).thenReturn(List.of(company));
        OpenDartClient.CorpCodeEntry entry =
                new OpenDartClient.CorpCodeEntry("00126380", "테스트", "", "20260101");
        when(client.findCorpCodes(Set.of("테스트"))).thenReturn(List.of(entry));
        when(client.fetchCompany("00126380")).thenThrow(new IllegalStateException("API error"));

        OpenDartProfileService.SyncResult result = service.syncProfiles(10);

        assertThat(result).isEqualTo(new OpenDartProfileService.SyncResult(1, 1, 0, 0, 1));
        verify(snapshotWriter, never()).save(any(), anyString(), anyString(), anyString());
    }

    @Test
    void syncReturnsFailedAllWhenCorpCodeLookupFails() {
        CompanyEntity company = mock(CompanyEntity.class);
        when(company.getDisplayName()).thenReturn("테스트");
        when(companyRepository.findOpenDartCandidates(PageRequest.of(0, 10))).thenReturn(List.of(company));
        when(client.findCorpCodes(Set.of("테스트"))).thenThrow(new IllegalStateException("API error"));

        OpenDartProfileService.SyncResult result = service.syncProfiles(10);

        assertThat(result).isEqualTo(new OpenDartProfileService.SyncResult(1, 0, 0, 0, 1));
    }

    @Test
    void syncReturnsZeroWhenNoCandidates() {
        when(companyRepository.findOpenDartCandidates(PageRequest.of(0, 10))).thenReturn(List.of());

        OpenDartProfileService.SyncResult result = service.syncProfiles(10);

        assertThat(result).isEqualTo(new OpenDartProfileService.SyncResult(0, 0, 0, 0, 0));
    }
}

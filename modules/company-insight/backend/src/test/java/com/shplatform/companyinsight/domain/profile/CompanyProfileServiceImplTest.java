package com.shplatform.companyinsight.domain.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shplatform.companyinsight.infrastructure.company.CompanyEntity;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import com.shplatform.companyinsight.infrastructure.fsc.FscCorpBasicClient;
import com.shplatform.companyinsight.infrastructure.snapshot.SourceSnapshotWriter;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class CompanyProfileServiceImplTest {

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private FscCorpBasicClient client;

    @Mock
    private SourceSnapshotWriter snapshotWriter;

    @InjectMocks
    private CompanyProfileServiceImpl service;

    @Test
    void syncAppliesMatchedProfileAndSavesSnapshot() {
        CompanyEntity company = mock(CompanyEntity.class);
        when(company.getId()).thenReturn(1L);
        when(company.getBizNo()).thenReturn("1234567890");
        when(company.getCorpRegNo()).thenReturn(null);
        when(company.getDisplayName()).thenReturn("테스트회사");
        when(companyRepository.findProfileCandidates(PageRequest.of(0, 10))).thenReturn(List.of(company));
        FscCorpBasicClient.OutlineRow row = new FscCorpBasicClient.OutlineRow(
                "1101110000000", "테스트회사", "홍길동", "123-45-67890", "20080506",
                "전기기기 제조업", "주요사업", "12", "서울시", "", "03051", "{\"crno\":\"1101110000000\"}");
        when(client.fetchOutline(null, "테스트회사")).thenReturn(List.of(row));

        CompanyProfileService.SyncResult result = service.syncProfiles(10);

        assertThat(result).isEqualTo(new CompanyProfileService.SyncResult(1, 1, 0, 0));
        verify(company).setRepresentativeName("홍길동");
        verify(company).setFoundedDate(LocalDate.of(2008, 5, 6));
        verify(company).setCorpRegNo("1101110000000");
        verify(company).setIndustryName("전기기기 제조업");
        verify(company).setEmployeeCount(12);
        verify(companyRepository).save(company);
        verify(snapshotWriter).save(1L, "FSC_CORP_BASIC", "1234567890", row.rawJson());
    }

    @Test
    void syncMarksUnmatchedWithEmptySnapshot() {
        CompanyEntity company = mock(CompanyEntity.class);
        when(company.getId()).thenReturn(2L);
        when(company.getBizNo()).thenReturn("9999999999");
        when(company.getCorpRegNo()).thenReturn(null);
        when(company.getDisplayName()).thenReturn("없는회사");
        when(companyRepository.findProfileCandidates(PageRequest.of(0, 10))).thenReturn(List.of(company));
        when(client.fetchOutline(null, "없는회사")).thenReturn(List.of());

        CompanyProfileService.SyncResult result = service.syncProfiles(10);

        assertThat(result).isEqualTo(new CompanyProfileService.SyncResult(1, 0, 1, 0));
        verify(companyRepository, never()).save(any());
        verify(snapshotWriter).save(2L, "FSC_CORP_BASIC", "9999999999", "{}");
    }

    @Test
    void syncCountsFailedWithoutSnapshot() {
        CompanyEntity company = mock(CompanyEntity.class);
        when(company.getId()).thenReturn(3L);
        when(company.getBizNo()).thenReturn("1111111111");
        when(company.getCorpRegNo()).thenReturn(null);
        when(company.getDisplayName()).thenReturn("오류회사");
        when(companyRepository.findProfileCandidates(PageRequest.of(0, 10))).thenReturn(List.of(company));
        when(client.fetchOutline(null, "오류회사")).thenThrow(new IllegalStateException("API error"));

        CompanyProfileService.SyncResult result = service.syncProfiles(10);

        assertThat(result).isEqualTo(new CompanyProfileService.SyncResult(1, 0, 0, 1));
        verify(snapshotWriter, never()).save(any(), anyString(), anyString(), anyString());
    }
}

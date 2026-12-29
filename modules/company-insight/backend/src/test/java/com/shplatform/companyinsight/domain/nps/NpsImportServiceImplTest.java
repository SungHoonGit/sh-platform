package com.shplatform.companyinsight.domain.nps;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shplatform.companyinsight.infrastructure.address.CompanyAddressRepository;
import com.shplatform.companyinsight.infrastructure.company.CompanyEntity;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import com.shplatform.companyinsight.infrastructure.nps.NpsApiClient;
import com.shplatform.companyinsight.infrastructure.nps.NpsBulkWriter;
import com.shplatform.companyinsight.infrastructure.nps.NpsWorkplaceMonthlyRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NpsImportServiceImplTest {

    @Mock
    private NpsWorkplaceMonthlyRepository npsRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyAddressRepository addressRepository;

    @Mock
    private NpsApiClient apiClient;

    @Mock
    private NpsBulkWriter bulkWriter;

    @InjectMocks
    private NpsImportServiceImpl service;

    @Test
    void importApiSavesRowsAndWorkplaceAddress() {
        when(apiClient.resolveUddi()).thenReturn("uddi:test");
        when(apiClient.fetchPage("uddi:test", 1, 2)).thenReturn(new NpsApiClient.PageResult(List.of(
                new NpsApiClient.NpsRow("1208800767", "테스트상사", "서울시 중구 세종대로 1", "04524", null,
                        10, 100000L, 1, 1, "202611", "uddi:test"),
                new NpsApiClient.NpsRow("1208800768", "테스트상사2", "서울시 중구 세종대로 2", "04525", null,
                        5, 50000L, 0, 0, "202611", "uddi:test")), 2));
        when(npsRepository.existsByBizNoAndReferenceYyyymmAndWorkplaceNameNorm(anyString(), anyString(), anyString()))
                .thenReturn(false);
        when(companyRepository.findFirstByBizNo(anyString())).thenReturn(Optional.empty());
        when(npsRepository.findFirstByBizNoOrderByIdAsc(anyString())).thenReturn(Optional.empty());
        CompanyEntity savedCompany = mock(CompanyEntity.class);
        when(savedCompany.getId()).thenReturn(1L);
        when(companyRepository.save(any(CompanyEntity.class))).thenReturn(savedCompany);
        when(addressRepository.existsByCompanyIdAndAddressTypeAndAddressText(any(), anyString(), anyString()))
                .thenReturn(false);
        when(addressRepository.existsByCompanyId(any())).thenReturn(false);

        NpsImportService.ImportResult result = service.importApi(2);

        assertThat(result).isEqualTo(new NpsImportService.ImportResult(2, 2, 0, 0));
        verify(npsRepository, times(2)).save(any());
        verify(addressRepository, times(2)).save(any());
        verify(companyRepository, times(2)).save(any(CompanyEntity.class));
    }

    @Test
    void importHistorySavesRowsForExistingCompanyWithoutCreatingCompany() {
        when(apiClient.resolveUddiHistory(12)).thenReturn(List.of(
                new NpsApiClient.UddiMonth("uddi:test", "2026-10", "202610")));
        when(npsRepository.findHistoryCandidates(12, 100)).thenReturn(List.<Object[]>of(
                new Object[] {7L, "1208800767", 1L}));
        when(apiClient.fetchByBizNo("uddi:test", "1208800767")).thenReturn(List.of(
                new NpsApiClient.NpsRow("1208800767", "테스트상사", "서울시 중구 세종대로 1", "04524", null,
                        10, 100000L, 1, 1, "202610", "uddi:test")));
        when(npsRepository.existsByBizNoAndReferenceYyyymmAndWorkplaceNameNorm(anyString(), anyString(), anyString()))
                .thenReturn(false);
        when(addressRepository.existsByCompanyIdAndAddressTypeAndAddressText(7L, "WORKPLACE", "서울시 중구 세종대로 1"))
                .thenReturn(false);
        when(addressRepository.existsByCompanyId(7L)).thenReturn(false);

        NpsImportService.ImportResult result = service.importHistory(12, 100);

        assertThat(result).isEqualTo(new NpsImportService.ImportResult(1, 1, 0, 0));
        verify(npsRepository).save(any());
        verify(addressRepository).save(any());
        verify(companyRepository, never()).save(any());
    }

    @Test
    void importSnapshotWritesPagesThroughBulkWriter() {
        when(apiClient.resolveUddi()).thenReturn("uddi:test");
        List<NpsApiClient.NpsRow> rows = List.of(
                new NpsApiClient.NpsRow("1208800767", "테스트상사", "서울시 중구 세종대로 1", "04524", null,
                        10, 100000L, 1, 1, "202611", "uddi:test"));
        when(apiClient.fetchPage("uddi:test", 1, 1000)).thenReturn(new NpsApiClient.PageResult(rows, 1));
        when(bulkWriter.writePage(rows))
                .thenReturn(new NpsBulkWriter.WriteResult(1, 1, 0, 0, 1, 1));

        List<String> events = new ArrayList<>();
        NpsImportService.ImportResult result = service.importSnapshot(0, (processed, total, detail) ->
                events.add(processed + "/" + total + "/" + detail));

        assertThat(result).isEqualTo(new NpsImportService.ImportResult(1, 1, 0, 0));
        assertThat(events).containsExactly("1/1/page=1, inserted=1, skipped=0, failed=0");
        verify(bulkWriter).writePage(rows);
        verify(npsRepository, never()).save(any());
    }
}

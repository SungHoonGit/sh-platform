package com.shplatform.companyinsight.domain.nps;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shplatform.companyinsight.infrastructure.address.CompanyAddressRepository;
import com.shplatform.companyinsight.infrastructure.company.CompanyEntity;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import com.shplatform.companyinsight.infrastructure.nps.NpsApiClient;
import com.shplatform.companyinsight.infrastructure.nps.NpsWorkplaceMonthlyRepository;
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

    @InjectMocks
    private NpsImportServiceImpl service;

    @Test
    void importApiSavesRowsAndWorkplaceAddress() {
        when(apiClient.resolveUddi()).thenReturn("uddi:test");
        when(apiClient.fetchPage("uddi:test", 1, 2)).thenReturn(new NpsApiClient.PageResult(List.of(
                new NpsApiClient.NpsRow("1208800767", "테스트상사", "서울시 중구 세종대로 1", "04524",
                        10, 100000L, 1, 1, "202611", "uddi:test"),
                new NpsApiClient.NpsRow("1208800768", "테스트상사2", "서울시 중구 세종대로 2", "04525",
                        5, 50000L, 0, 0, "202611", "uddi:test")), 2));
        when(npsRepository.existsByBizNoAndReferenceYyyymmAndWorkplaceNameNorm(anyString(), anyString(), anyString()))
                .thenReturn(false);
        when(companyRepository.findFirstByBizNo(anyString())).thenReturn(Optional.empty());
        when(companyRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(addressRepository.existsByCompanyIdAndAddressTypeAndAddressText(any(), anyString(), anyString()))
                .thenReturn(false);
        when(addressRepository.existsByCompanyId(any())).thenReturn(false);

        NpsImportService.ImportResult result = service.importApi(2);

        assertThat(result).isEqualTo(new NpsImportService.ImportResult(2, 2, 0, 0));
        verify(npsRepository, times(2)).save(any());
        verify(addressRepository, times(2)).save(any());
        verify(companyRepository, times(2)).save(any(CompanyEntity.class));
    }
}

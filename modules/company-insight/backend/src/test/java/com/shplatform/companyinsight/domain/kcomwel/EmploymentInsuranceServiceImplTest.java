package com.shplatform.companyinsight.domain.kcomwel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shplatform.companyinsight.infrastructure.company.CompanyEntity;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import com.shplatform.companyinsight.infrastructure.kcomwel.EmploymentInsuranceEntity;
import com.shplatform.companyinsight.infrastructure.kcomwel.EmploymentInsuranceRepository;
import com.shplatform.companyinsight.infrastructure.kcomwel.KcomwelInsuranceClient;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class EmploymentInsuranceServiceImplTest {

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private EmploymentInsuranceRepository insuranceRepository;

    @Mock
    private KcomwelInsuranceClient client;

    @InjectMocks
    private EmploymentInsuranceServiceImpl service;

    @Test
    void syncUpsertsItemsForBothInsuranceTypes() {
        CompanyEntity company = mock(CompanyEntity.class);
        when(company.getId()).thenReturn(1L);
        when(company.getBizNo()).thenReturn("1234567890");
        when(companyRepository.findByBizNoIsNotNullOrderByIdAsc(PageRequest.of(0, 10)))
                .thenReturn(List.of(company));
        KcomwelInsuranceClient.StatusItem item = new KcomwelInsuranceClient.StatusItem(
                "1234567890", "1", "테스트사업장", "50", "강원 원주시", "26336", "19950701",
                "", "", "28519", "기타 제조업", "1");
        when(client.fetch("1234567890", "1")).thenReturn(List.of(item));
        when(client.fetch("1234567890", "2")).thenReturn(List.of());
        when(insuranceRepository.findByCompanyIdAndInsuranceType(1L, "1")).thenReturn(Optional.empty());

        EmploymentInsuranceService.SyncResult result = service.sync(10);

        assertThat(result).isEqualTo(new EmploymentInsuranceService.SyncResult(1, 1, 0, 0));
        ArgumentCaptor<EmploymentInsuranceEntity> captor = ArgumentCaptor.forClass(EmploymentInsuranceEntity.class);
        verify(insuranceRepository).save(captor.capture());
        EmploymentInsuranceEntity saved = captor.getValue();
        assertThat(saved.getCompanyId()).isEqualTo(1L);
        assertThat(saved.getInsuranceType()).isEqualTo("1");
        assertThat(saved.getWorkplaceName()).isEqualTo("테스트사업장");
        assertThat(saved.getPermanentCount()).isEqualTo(50);
        assertThat(saved.getAccidentIndustryNm()).isEqualTo("기타 제조업");
    }

    @Test
    void syncCountsFailuresAndUnmatched() {
        CompanyEntity company = mock(CompanyEntity.class);
        when(company.getId()).thenReturn(2L);
        when(company.getBizNo()).thenReturn("9999999999");
        when(companyRepository.findByBizNoIsNotNullOrderByIdAsc(PageRequest.of(0, 10)))
                .thenReturn(List.of(company));
        when(client.fetch("9999999999", "1")).thenThrow(new IllegalStateException("API error"));
        when(client.fetch("9999999999", "2")).thenThrow(new IllegalStateException("API error"));

        EmploymentInsuranceService.SyncResult result = service.sync(10);

        assertThat(result).isEqualTo(new EmploymentInsuranceService.SyncResult(1, 0, 1, 2));
        verify(insuranceRepository, never()).save(any());
    }
}

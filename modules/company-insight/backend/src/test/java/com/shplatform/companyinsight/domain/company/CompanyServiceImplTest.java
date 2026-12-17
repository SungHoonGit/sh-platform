package com.shplatform.companyinsight.domain.company;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shplatform.common.exception.BusinessException;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CompanyServiceImplTest {

    @Mock
    private CompanyRepository companyRepository;

    @InjectMocks
    private CompanyServiceImpl service;

    @Test
    void mapPointsMapsRowsAndClampsLimit() {
        when(companyRepository.findMapPoints(37.0, 126.0, 38.0, 128.0, 500))
                .thenReturn(List.<Object[]>of(new Object[] {
                        1L, "테스트회사", new BigDecimal("37.5000000"), new BigDecimal("127.0000000"), "서울시 중구"
                }));

        List<CompanyService.CompanyMapPoint> points = service.mapPoints(37.0, 126.0, 38.0, 128.0, 1000);

        assertThat(points).containsExactly(
                new CompanyService.CompanyMapPoint(1L, "테스트회사", 37.5, 127.0, "서울시 중구"));
    }

    @Test
    void mapPointsClampsMinimumLimit() {
        when(companyRepository.findMapPoints(37.0, 126.0, 38.0, 128.0, 1)).thenReturn(List.of());

        assertThat(service.mapPoints(37.0, 126.0, 38.0, 128.0, 0)).isEmpty();
        verify(companyRepository).findMapPoints(37.0, 126.0, 38.0, 128.0, 1);
    }

    @Test
    void searchReturnsEmptyForBlankKeyword() {
        assertThat(service.search("  ", 10)).isEmpty();
    }

    @Test
    void getThrowsWhenNotFound() {
        when(companyRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(9L)).isInstanceOf(BusinessException.class);
    }
}

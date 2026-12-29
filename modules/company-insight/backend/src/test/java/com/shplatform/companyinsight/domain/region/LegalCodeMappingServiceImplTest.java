package com.shplatform.companyinsight.domain.region;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shplatform.companyinsight.infrastructure.address.CompanyAddressEntity;
import com.shplatform.companyinsight.infrastructure.address.CompanyAddressRepository;
import com.shplatform.companyinsight.infrastructure.region.JusoAddressClient;
import com.shplatform.companyinsight.infrastructure.region.LegalDistrictEntity;
import com.shplatform.companyinsight.infrastructure.region.LegalDistrictRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class LegalCodeMappingServiceImplTest {

    @Mock
    private CompanyAddressRepository addressRepository;

    @Mock
    private LegalDistrictRepository districtRepository;

    @Mock
    private JusoAddressClient jusoClient;

    @Mock
    private RegionStatsService regionStatsService;

    private static LegalDistrictEntity district(String regionCd, String sido, String sgg, String umd, String ri,
                                                String fullName, String lowName) {
        return new LegalDistrictEntity(regionCd, sido, sgg, umd, ri, fullName, lowName, "0000000000", 1, "", "");
    }

    @Test
    void mapPendingAppliesLocalParseThenJusoFallback() {
        CompanyAddressEntity local = mock(CompanyAddressEntity.class);
        when(local.getId()).thenReturn(1L);
        when(local.getAddressText()).thenReturn("서울특별시 강남구 역삼동 123");

        CompanyAddressEntity unmatched = mock(CompanyAddressEntity.class);
        when(unmatched.getId()).thenReturn(2L);
        when(unmatched.getAddressText()).thenReturn("세종대로 209");

        when(districtRepository.findAll()).thenReturn(List.of(
                district("1100000000", "11", "000", "000", "00", "서울특별시", "서울특별시"),
                district("1168000000", "11", "680", "000", "00", "서울특별시 강남구", "강남구"),
                district("1168010100", "11", "680", "101", "00", "서울특별시 강남구 역삼동", "역삼동")));
        when(addressRepository.findUnmappedAfter(eq(0L), any(Pageable.class)))
                .thenReturn(List.of(local, unmatched));
        when(jusoClient.isConfigured()).thenReturn(true);
        when(jusoClient.searchAdmCd("세종대로 209")).thenReturn(Optional.of("1111011900"));

        LegalCodeMappingServiceImpl service = new LegalCodeMappingServiceImpl(addressRepository, districtRepository, jusoClient, regionStatsService);
        LegalCodeMappingService.MapResult result = service.mapPending(100, true);

        assertThat(result).isEqualTo(new LegalCodeMappingService.MapResult(2, 1, 1, 0));
        verify(local).applyLegalCode("1168010100", "LOCAL_PARSE");
        verify(unmatched).applyLegalCode("1111011900", "JUSO");
        verify(jusoClient).searchAdmCd(anyString());
    }

    @Test
    void statusInitiallyNotRunning() {
        LegalCodeMappingServiceImpl service = new LegalCodeMappingServiceImpl(addressRepository, districtRepository, jusoClient, regionStatsService);

        LegalCodeMappingService.MappingStatus status = service.status();

        assertThat(status.running()).isFalse();
        assertThat(status.result()).isNull();
        assertThat(status.error()).isNull();
    }

    @Test
    void mapPendingReturnsEmptyWhenNoDistricts() {
        when(districtRepository.findAll()).thenReturn(List.of());
        when(addressRepository.findUnmappedAfter(eq(0L), any(Pageable.class))).thenReturn(List.of());

        LegalCodeMappingServiceImpl service = new LegalCodeMappingServiceImpl(addressRepository, districtRepository, jusoClient, regionStatsService);
        LegalCodeMappingService.MapResult result = service.mapPending(100, false);

        assertThat(result).isEqualTo(new LegalCodeMappingService.MapResult(0, 0, 0, 0));
    }
}

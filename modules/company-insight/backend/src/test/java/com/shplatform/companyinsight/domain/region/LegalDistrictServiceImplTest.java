package com.shplatform.companyinsight.domain.region;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shplatform.companyinsight.infrastructure.region.LegalDistrictEntity;
import com.shplatform.companyinsight.infrastructure.region.LegalDistrictRepository;
import com.shplatform.companyinsight.infrastructure.region.StanReginCdClient;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class LegalDistrictServiceImplTest {

    @Mock
    private LegalDistrictRepository repository;

    @Mock
    private StanReginCdClient client;

    @InjectMocks
    private LegalDistrictServiceImpl service;

    private static StanReginCdClient.Row row(String regionCd) {
        return new StanReginCdClient.Row(regionCd, "11", "680", "101", "00",
                "서울특별시 강남구 역삼동", "역삼동", "1168000000", 1, "", "");
    }

    @Test
    void syncAllPagesUntilTotalCount() {
        when(client.isConfigured()).thenReturn(true);
        when(client.fetchPage(1)).thenReturn(new StanReginCdClient.Page(3, List.of(row("1168010100"), row("1168010300"))));
        when(client.fetchPage(2)).thenReturn(new StanReginCdClient.Page(3, List.of(row("1168010400"))));

        LegalDistrictService.SyncResult result = service.syncAll();

        assertThat(result).isEqualTo(new LegalDistrictService.SyncResult(3, 3, 2));
        verify(repository, times(2)).saveAll(any());
    }

    @Test
    void searchMapsEntityToView() {
        LegalDistrictEntity entity = new LegalDistrictEntity("1168010300", "11", "680", "103", "00",
                "서울특별시 강남구 대치동", "대치동", "1168000000", 3, "", "");
        when(repository.findByLocataddNmContainingIgnoreCaseOrderByRegionCdAsc(any(), any(Pageable.class)))
                .thenReturn(List.of(entity));

        List<LegalDistrictService.LegalDistrictView> views = service.search("강남구 대치", 50);

        assertThat(views).hasSize(1);
        assertThat(views.get(0).regionCd()).isEqualTo("1168010300");
        assertThat(views.get(0).locataddNm()).isEqualTo("서울특별시 강남구 대치동");
    }

    @Test
    void searchReturnsEmptyForBlankQuery() {
        assertThat(service.search("  ", 10)).isEmpty();
        assertThat(service.search(null, 10)).isEmpty();
    }

    @Test
    void syncAllThrowsWhenNotConfigured() {
        when(client.isConfigured()).thenReturn(false);

        org.assertj.core.api.Assertions.assertThatThrownBy(service::syncAll)
                .isInstanceOf(IllegalStateException.class);
        verify(repository, times(0)).saveAll(any());
    }
}

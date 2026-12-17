package com.shplatform.companyinsight.domain.sbiz;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shplatform.companyinsight.infrastructure.sbiz.SbizStoreClient;
import com.shplatform.companyinsight.infrastructure.sbiz.SbizStoreEntity;
import com.shplatform.companyinsight.infrastructure.sbiz.SbizStoreRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SbizStoreServiceImplTest {

    @Mock
    private SbizStoreRepository repository;

    @Mock
    private SbizStoreClient client;

    @InjectMocks
    private SbizStoreServiceImpl service;

    @Test
    void syncAreaInsertsAndUpdatesRows() {
        when(client.fetchRectangle(126.9, 37.5, 127.0, 37.6, 1, 10)).thenReturn(
                new SbizStoreClient.FetchResult(2, List.of(row("B1", "카페A"), row("B2", "카페B"))));
        when(repository.findByBizesId("B1")).thenReturn(Optional.empty());
        SbizStoreEntity existing = new SbizStoreEntity();
        when(repository.findByBizesId("B2")).thenReturn(Optional.of(existing));

        SbizStoreService.SyncResult result = service.syncArea(37.5, 126.9, 37.6, 127.0, 10);

        assertThat(result).isEqualTo(new SbizStoreService.SyncResult(2, 1, 1, 0));
        verify(repository, times(2)).save(any());
    }

    @Test
    void syncAreaRejectsInvalidBounds() {
        assertThatThrownBy(() -> service.syncArea(37.6, 126.9, 37.5, 127.0, 10))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void mapPointsMapsProjectionAndClampsLimit() {
        when(repository.findMapStores(37.5, 126.9, 37.6, 127.0, "카페", 500)).thenReturn(List.<Object[]>of(
                new Object[]{1L, "B1", "카페A", "커피점/카페", "커피전문점", "서울시 중구 1", 37.55, 126.95}));

        List<SbizStoreService.StoreMapPoint> points = service.mapPoints(37.5, 126.9, 37.6, 127.0, " 카페 ", 9999);

        assertThat(points).hasSize(1);
        assertThat(points.get(0)).isEqualTo(new SbizStoreService.StoreMapPoint(
                1L, "B1", "카페A", "커피점/카페", "커피전문점", "서울시 중구 1", 37.55, 126.95));
    }

    private SbizStoreClient.StoreRow row(String id, String name) {
        return new SbizStoreClient.StoreRow(id, name, null, "Q", "음식", "Q12", "커피점/카페",
                "Q12A01", "커피전문점", null, null, "11", "서울특별시", "11140", "중구",
                null, null, null, "서울시 중구 1", "04524", 37.55, 126.95, "202606");
    }
}

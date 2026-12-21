package com.shplatform.companyinsight.domain.geocode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shplatform.companyinsight.infrastructure.address.CompanyAddressEntity;
import com.shplatform.companyinsight.infrastructure.address.CompanyAddressRepository;
import com.shplatform.companyinsight.infrastructure.geocode.NaverGeocodingClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class GeocodingServiceImplTest {

    @Mock
    private CompanyAddressRepository addressRepository;

    @Mock
    private NaverGeocodingClient client;

    @Mock
    private PostalCentroidService postalCentroidService;

    @InjectMocks
    private GeocodingServiceImpl service;

    @Test
    void geocodePendingMarksMatchedAndFailed() {
        CompanyAddressEntity ok = address(1L, "서울시 중구 세종대로 1");
        CompanyAddressEntity none = address(2L, "없는 주소");
        when(addressRepository.findPendingGeocode(any(PageRequest.class))).thenReturn(List.of(ok, none));
        when(client.geocode(ok.getAddressText()))
                .thenReturn(Optional.of(new NaverGeocodingClient.Coordinate(37.5, 127.0)));
        when(client.geocode(none.getAddressText())).thenReturn(Optional.empty());
        when(addressRepository.countPendingGeocode()).thenReturn(0L);

        List<String> events = new ArrayList<>();
        GeocodingService.Result result = service.geocodePending(10, (processed, total, detail) ->
                events.add(processed + "/" + total + "/" + detail));

        assertThat(result).isEqualTo(new GeocodingService.Result(2, 1, 1, 0, 0));
        assertThat(events).contains("1/0/matched=1, failed=0", "2/0/matched=1, failed=1");
        assertThat(ok.getGeocodeStatus()).isEqualTo("MATCHED");
        assertThat(ok.getLatitude()).isEqualByComparingTo("37.5");
        assertThat(ok.getLongitude()).isEqualByComparingTo("127.0");
        assertThat(none.getGeocodeStatus()).isEqualTo("FAILED");
        verify(addressRepository, times(2)).save(any());
    }

    @Test
    void geocodePendingAbortsOnApiErrorWithoutMarkingRow() {
        CompanyAddressEntity row = address(1L, "서울시 중구 세종대로 1");
        when(addressRepository.findPendingGeocode(any(PageRequest.class))).thenReturn(List.of(row));
        when(client.geocode(row.getAddressText())).thenThrow(new IllegalStateException("Naver geocode HTTP 429"));
        when(addressRepository.countPendingGeocode()).thenReturn(1L);

        GeocodingService.Result result = service.geocodePending(10);

        assertThat(result).isEqualTo(new GeocodingService.Result(0, 0, 0, 1, 0));
        assertThat(row.getGeocodeStatus()).isEqualTo("PENDING");
        verify(addressRepository, never()).save(any());
    }

    @Test
    void geocodePendingFallsBackToCachedPostalCentroid() {
        CompanyAddressEntity row = address(1L, "서울특별시 금천구 가산디지털1로");
        row.setPostalCode("08501");
        when(addressRepository.findPendingGeocode(any(PageRequest.class))).thenReturn(List.of(row));
        when(client.geocode(row.getAddressText())).thenReturn(Optional.empty());
        when(postalCentroidService.findCached("08501"))
                .thenReturn(Optional.of(new GeocodeCoordinate(37.48, 126.87)));
        when(addressRepository.countPendingGeocode()).thenReturn(0L);

        GeocodingService.Result result = service.geocodePending(10);

        assertThat(result).isEqualTo(new GeocodingService.Result(1, 1, 0, 0, 1));
        assertThat(row.getGeocodeStatus()).isEqualTo("MATCHED");
        assertThat(row.getGeocodeSource()).isEqualTo("OSM_NOMINATIM_POSTAL");
        assertThat(row.getLatitude()).isEqualByComparingTo("37.48");
        assertThat(row.getLongitude()).isEqualByComparingTo("126.87");
    }

    private CompanyAddressEntity address(Long id, String text) {
        CompanyAddressEntity e = new CompanyAddressEntity();
        e.setCompanyId(1L);
        e.setAddressType("WORKPLACE");
        e.setAddressText(text);
        e.setGeocodeStatus("PENDING");
        e.setIsPrimary(true);
        return e;
    }
}

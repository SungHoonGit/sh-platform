package com.shplatform.companyinsight.domain.geocode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shplatform.companyinsight.infrastructure.address.CompanyAddressRepository;
import com.shplatform.companyinsight.infrastructure.geocode.OsmPostalCentroidClient;
import com.shplatform.companyinsight.infrastructure.geocode.PostalCodeCentroidEntity;
import com.shplatform.companyinsight.infrastructure.geocode.PostalCodeCentroidRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class PostalCentroidServiceImplTest {

    @Mock
    private CompanyAddressRepository addressRepository;

    @Mock
    private PostalCodeCentroidRepository centroidRepository;

    @Mock
    private OsmPostalCentroidClient client;

    private PostalCentroidServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PostalCentroidServiceImpl(addressRepository, centroidRepository, client, true);
    }

    @Test
    void findCachedReturnsStoredCoordinate() {
        PostalCodeCentroidEntity entity = new PostalCodeCentroidEntity("08501",
                new BigDecimal("37.4846227"), new BigDecimal("126.8784408"), "OSM_NOMINATIM");
        when(centroidRepository.findById("08501")).thenReturn(Optional.of(entity));

        assertThat(service.findCached("08501"))
                .contains(new GeocodeCoordinate(37.4846227, 126.8784408));
        assertThat(service.findCached("invalid")).isEmpty();
    }

    @Test
    void warmNextCachesFoundCoordinate() {
        when(addressRepository.findPostalCodesWithoutCentroid(any(PageRequest.class)))
                .thenReturn(List.of("08501"));
        when(client.lookup("08501"))
                .thenReturn(Optional.of(new GeocodeCoordinate(37.48462273846154, 126.87844083846154)));

        service.warmNext();

        ArgumentCaptor<PostalCodeCentroidEntity> captor = ArgumentCaptor.forClass(PostalCodeCentroidEntity.class);
        verify(centroidRepository).save(captor.capture());
        assertThat(captor.getValue().getPostalCode()).isEqualTo("08501");
        assertThat(captor.getValue().getLatitude()).isEqualByComparingTo("37.4846227");
        assertThat(captor.getValue().getLongitude()).isEqualByComparingTo("126.8784408");
    }

    @Test
    void warmNextCachesNotFoundResult() {
        when(addressRepository.findPostalCodesWithoutCentroid(any(PageRequest.class)))
                .thenReturn(List.of("99999"));
        when(client.lookup("99999")).thenReturn(Optional.empty());

        service.warmNext();

        ArgumentCaptor<PostalCodeCentroidEntity> captor = ArgumentCaptor.forClass(PostalCodeCentroidEntity.class);
        verify(centroidRepository).save(captor.capture());
        assertThat(captor.getValue().getPostalCode()).isEqualTo("99999");
        assertThat(captor.getValue().getLatitude()).isNull();
    }

    @Test
    void warmNextDoesNotCacheTransientFailure() {
        when(addressRepository.findPostalCodesWithoutCentroid(any(PageRequest.class)))
                .thenReturn(List.of("08501"));
        when(client.lookup("08501")).thenThrow(new IllegalStateException("Nominatim HTTP 503"));

        service.warmNext();

        verify(centroidRepository, never()).save(any());
    }

    @Test
    void warmNextSkipsLookupForInvalidPostalCode() {
        when(addressRepository.findPostalCodesWithoutCentroid(any(PageRequest.class)))
                .thenReturn(List.of("ABCDE"));

        service.warmNext();

        verify(client, never()).lookup(any());
        verify(centroidRepository).save(any(PostalCodeCentroidEntity.class));
    }

    @Test
    void warmNextDoesNothingWhenDisabled() {
        PostalCentroidServiceImpl disabled = new PostalCentroidServiceImpl(
                addressRepository, centroidRepository, client, false);

        disabled.warmNext();

        verify(addressRepository, never()).findPostalCodesWithoutCentroid(any());
    }
}

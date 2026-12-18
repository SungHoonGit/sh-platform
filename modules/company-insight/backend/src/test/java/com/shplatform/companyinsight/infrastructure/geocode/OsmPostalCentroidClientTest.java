package com.shplatform.companyinsight.infrastructure.geocode;

import static org.assertj.core.api.Assertions.assertThat;

import com.shplatform.companyinsight.domain.geocode.GeocodeCoordinate;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class OsmPostalCentroidClientTest {

    @Test
    void parseNominatimResult() throws Exception {
        String body = "[{\"lat\":\"37.4846227\",\"lon\":\"126.8784408\",\"name\":\"08501\"}]";

        assertThat(OsmPostalCentroidClient.parse(body))
                .contains(new GeocodeCoordinate(37.4846227, 126.8784408));
    }

    @Test
    void parseEmptyResult() throws Exception {
        assertThat(OsmPostalCentroidClient.parse("[]")).isEqualTo(Optional.empty());
    }
}

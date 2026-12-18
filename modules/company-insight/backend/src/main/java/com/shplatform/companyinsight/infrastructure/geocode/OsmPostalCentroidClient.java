package com.shplatform.companyinsight.infrastructure.geocode;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shplatform.companyinsight.domain.geocode.GeocodeCoordinate;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * OpenStreetMap Nominatim으로 우편번호 중심점을 조회한다.
 * 공개 인스턴스 사용 정책에 따라 호출 간격은 호출자(워머)가 1초 이상 유지한다.
 */
@Component
public class OsmPostalCentroidClient {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final String baseUrl;
    private final String userAgent;

    public OsmPostalCentroidClient(
            @Value("${company-insight.geocode.nominatim-base-url:https://nominatim.openstreetmap.org}") String baseUrl,
            @Value("${company-insight.geocode.nominatim-user-agent:sh-platform-company-insight/1.0 (+https://sunghoonyk.duckdns.org/company/)}")
                    String userAgent) {
        this.baseUrl = baseUrl;
        this.userAgent = userAgent;
    }

    /**
     * 우편번호 중심점을 조회한다.
     *
     * @param postalCode 5자리 우편번호
     * @return 좌표(검색 결과 없으면 empty)
     * @throws IllegalStateException API 오류 또는 네트워크 오류
     */
    public Optional<GeocodeCoordinate> lookup(String postalCode) {
        try {
            String url = baseUrl.replaceAll("/+$", "")
                    + "/search?format=jsonv2&countrycodes=kr&limit=1&postalcode="
                    + URLEncoder.encode(postalCode, StandardCharsets.UTF_8);
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(TIMEOUT)
                    .header("User-Agent", userAgent)
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> response = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(5))
                    .build()
                    .send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("Nominatim HTTP " + response.statusCode());
            }
            return parse(response.body());
        } catch (IllegalStateException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Nominatim lookup interrupted", e);
        } catch (Exception e) {
            throw new IllegalStateException("Nominatim lookup failed: " + e.getMessage(), e);
        }
    }

    static Optional<GeocodeCoordinate> parse(String body) throws Exception {
        JsonNode root = MAPPER.readTree(body);
        JsonNode first = root.isArray() ? root.path(0) : root.path("features").path(0);
        if (first.isMissingNode() || first.isNull()) {
            return Optional.empty();
        }
        if (first.has("lat") && first.has("lon")) {
            return Optional.of(new GeocodeCoordinate(
                    Double.parseDouble(first.path("lat").asText()),
                    Double.parseDouble(first.path("lon").asText())));
        }
        JsonNode coordinates = first.path("geometry").path("coordinates");
        if (coordinates.isArray() && coordinates.size() >= 2) {
            return Optional.of(new GeocodeCoordinate(coordinates.get(1).asDouble(), coordinates.get(0).asDouble()));
        }
        return Optional.empty();
    }
}

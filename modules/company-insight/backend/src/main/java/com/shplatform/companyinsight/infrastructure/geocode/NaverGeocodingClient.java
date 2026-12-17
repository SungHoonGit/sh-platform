package com.shplatform.companyinsight.infrastructure.geocode;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
 * Naver Cloud Platform Geocoding API 클라이언트 (서버 전용, 키는 환경변수에서만 읽는다).
 */
@Component
public class NaverGeocodingClient {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final String clientId;
    private final String clientSecret;
    private final String baseUrl;

    public NaverGeocodingClient(
            @Value("${naver.geocoding.client-id:}") String clientId,
            @Value("${naver.geocoding.client-secret:}") String clientSecret,
            @Value("${naver.geocoding.base-url:https://maps.apigw.ntruss.com}") String baseUrl) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.baseUrl = baseUrl;
    }

    /** API 키가 설정되어 있는지 확인한다. */
    public boolean isConfigured() {
        return clientId != null && !clientId.isBlank() && clientSecret != null && !clientSecret.isBlank();
    }

    /**
     * 주소 문자열을 좌표로 변환한다.
     *
     * @param query 주소 문자열
     * @return 좌표(검색 결과 없으면 empty)
     * @throws IllegalStateException 키 미설정 또는 API 오류(HTTP 비정상/네트워크)
     */
    public Optional<Coordinate> geocode(String query) {
        if (!isConfigured()) {
            throw new IllegalStateException("NAVER_GEOCODING keys not configured");
        }
        try {
            String url = baseUrl.replaceAll("/+$", "")
                    + "/map-geocode/v2/geocode?query=" + URLEncoder.encode(query, StandardCharsets.UTF_8);
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(TIMEOUT)
                    .header("x-ncp-apigw-api-key-id", clientId)
                    .header("x-ncp-apigw-api-key", clientSecret)
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> response = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(5))
                    .build()
                    .send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("Naver geocode HTTP " + response.statusCode());
            }
            JsonNode root = MAPPER.readTree(response.body());
            JsonNode addr = root.path("addresses").path(0);
            if (addr.isMissingNode() || addr.isNull()) {
                return Optional.empty();
            }
            double lng = Double.parseDouble(addr.path("x").asText());
            double lat = Double.parseDouble(addr.path("y").asText());
            return Optional.of(new Coordinate(lat, lng));
        } catch (IllegalStateException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Naver geocode interrupted", e);
        } catch (Exception e) {
            throw new IllegalStateException("Naver geocode failed: " + e.getMessage(), e);
        }
    }

    public record Coordinate(double latitude, double longitude) {}
}

package com.shplatform.companyinsight.infrastructure.region;

import com.fasterxml.jackson.databind.JsonNode;
import com.shplatform.companyinsight.infrastructure.openapi.OpenApiHttp;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 행정안전부 주소기반산업지원서비스 도로명주소 검색 API로 주소의 admCd(법정동 코드)를 조회한다. */
@Component
public class JusoAddressClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final String baseUrl;
    private final String confirmKey;

    public JusoAddressClient(
            @Value("${juso.base-url:https://business.juso.go.kr}") String baseUrl,
            @Value("${juso.confirm-key:}") String confirmKey) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.confirmKey = confirmKey;
    }

    public boolean isConfigured() {
        return confirmKey != null && !confirmKey.isBlank();
    }

    public Optional<String> searchAdmCd(String keyword) {
        if (!isConfigured() || keyword == null || keyword.isBlank()) {
            return Optional.empty();
        }
        String url = baseUrl + "/addrlink/addrLinkApi.do?confmKey="
                + URLEncoder.encode(confirmKey, StandardCharsets.UTF_8)
                + "&keyword=" + URLEncoder.encode(keyword.trim(), StandardCharsets.UTF_8)
                + "&currentPage=1&countPerPage=1&resultType=json";
        try {
            return parseAdmCd(OpenApiHttp.get(url, TIMEOUT));
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
    }

    static Optional<String> parseAdmCd(String body) {
        JsonNode root = OpenApiHttp.json(body);
        JsonNode common = root.path("results").path("common");
        if (!"0".equals(common.path("errorCode").asText(""))) {
            return Optional.empty();
        }
        JsonNode juso = root.path("results").path("juso");
        if (!juso.isArray() || juso.isEmpty()) {
            return Optional.empty();
        }
        String admCd = juso.get(0).path("admCd").asText("").trim();
        return admCd.length() == 10 ? Optional.of(admCd) : Optional.empty();
    }
}

package com.shplatform.companyinsight.infrastructure.sbiz;

import com.fasterxml.jackson.databind.JsonNode;
import com.shplatform.companyinsight.infrastructure.openapi.OpenApiHttp;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 소상공인시장진흥공단 상가(상권)정보 OpenAPI 클라이언트 (사각형 영역 내 상가업소 조회). */
@Component
public class SbizStoreClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final String baseUrl;
    private final String serviceKey;

    public SbizStoreClient(
            @Value("${data-go-kr.base-url:https://apis.data.go.kr}") String baseUrl,
            @Value("${data-go-kr.service-key:}") String serviceKey) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.serviceKey = serviceKey;
    }

    public boolean isConfigured() {
        return serviceKey != null && !serviceKey.isBlank();
    }

    /**
     * 사각형 영역(경위도 bbox) 내 상가업소의 한 페이지를 조회한다.
     *
     * @param minLng 남서 경도
     * @param minLat 남서 위도
     * @param maxLng 북동 경도
     * @param maxLat 북동 위도
     * @param pageNo 페이지 번호(1부터)
     * @param numOfRows 페이지당 건수
     * @return 상가업소 행과 전체 건수
     */
    public FetchResult fetchRectangle(double minLng, double minLat, double maxLng, double maxLat,
                                      int pageNo, int numOfRows) {
        if (!isConfigured()) {
            throw new IllegalStateException("DATA_GO_KR_SERVICE_KEY not configured");
        }
        String url = baseUrl + "/B553077/api/open/sdsc2/storeListInRectangle?type=json"
                + "&minx=" + minLng + "&miny=" + minLat + "&maxx=" + maxLng + "&maxy=" + maxLat
                + "&pageNo=" + pageNo + "&numOfRows=" + numOfRows
                + "&serviceKey=" + URLEncoder.encode(serviceKey, StandardCharsets.UTF_8);
        JsonNode root = OpenApiHttp.json(OpenApiHttp.get(url, TIMEOUT));
        JsonNode node = root.has("response") ? root.path("response") : root;
        String resultCode = node.path("header").path("resultCode").asText("");
        if (!resultCode.isEmpty() && !"00".equals(resultCode) && !"0".equals(resultCode)) {
            throw new IllegalStateException("SBIZ resultCode " + resultCode);
        }
        JsonNode body = node.path("body");
        int totalCount = body.path("totalCount").asInt(0);
        JsonNode items = body.path("items");
        List<StoreRow> rows = new ArrayList<>();
        if (items.isArray()) {
            for (JsonNode item : items) rows.add(toRow(item));
        } else if (items.isObject() && !items.isEmpty()) {
            rows.add(toRow(items));
        }
        return new FetchResult(totalCount, rows);
    }

    private StoreRow toRow(JsonNode n) {
        return new StoreRow(
                text(n, "bizesId"), text(n, "bizesNm"), text(n, "brchNm"),
                text(n, "indsLclsCd"), text(n, "indsLclsNm"),
                text(n, "indsMclsCd"), text(n, "indsMclsNm"),
                text(n, "indsSclsCd"), text(n, "indsSclsNm"),
                text(n, "ksicCd"), text(n, "ksicNm"),
                text(n, "ctprvnCd"), text(n, "ctprvnNm"),
                text(n, "signguCd"), text(n, "signguNm"),
                text(n, "adongCd"), text(n, "adongNm"),
                text(n, "lnoAdr"), text(n, "rdnmAdr"), text(n, "newZipcd"),
                number(n, "lat"), number(n, "lon"), text(n, "stdrYm"));
    }

    private String text(JsonNode n, String field) {
        JsonNode v = n.path(field);
        if (v.isMissingNode() || v.isNull()) return null;
        String s = v.asText("").trim();
        return s.isEmpty() ? null : s;
    }

    private Double number(JsonNode n, String field) {
        JsonNode v = n.path(field);
        if (v.isMissingNode() || v.isNull()) return null;
        if (v.isNumber()) return v.asDouble();
        String s = v.asText("").trim();
        if (s.isEmpty()) return null;
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public record FetchResult(int totalCount, List<StoreRow> rows) {}

    public record StoreRow(
            String bizesId, String bizesNm, String brchNm,
            String indsLclsCd, String indsLclsNm, String indsMclsCd, String indsMclsNm,
            String indsSclsCd, String indsSclsNm, String ksicCd, String ksicNm,
            String ctprvnCd, String ctprvnNm, String signguCd, String signguNm,
            String adongCd, String adongNm, String lnoAdr, String rdnmAdr, String newZipcd,
            Double lat, Double lon, String stdrYm) {}
}

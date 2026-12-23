package com.shplatform.companyinsight.infrastructure.region;

import com.fasterxml.jackson.databind.JsonNode;
import com.shplatform.companyinsight.infrastructure.openapi.OpenApiHttp;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 행정안전부 행정표준코드_법정동코드(15077871, StanReginCd) 클라이언트. */
@Component
public class StanReginCdClient {

    private static final Logger log = LoggerFactory.getLogger(StanReginCdClient.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(60);
    private static final int PAGE_SIZE = 1000;

    private final String baseUrl;
    private final String serviceKey;

    public StanReginCdClient(
            @Value("${data-go-kr.base-url:https://apis.data.go.kr}") String baseUrl,
            @Value("${data-go-kr.service-key:}") String serviceKey) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.serviceKey = serviceKey;
    }

    public boolean isConfigured() {
        return serviceKey != null && !serviceKey.isBlank();
    }

    public Page fetchPage(int pageNo) {
        if (!isConfigured()) {
            throw new IllegalStateException("DATA_GO_KR_SERVICE_KEY not configured");
        }
        String url = baseUrl + "/1741000/StanReginCd/getStanReginCdList?serviceKey="
                + URLEncoder.encode(serviceKey, StandardCharsets.UTF_8)
                + "&pageNo=" + pageNo + "&numOfRows=" + PAGE_SIZE + "&type=json";
        Page page = parsePage(OpenApiHttp.get(url, TIMEOUT));
        log.debug("StanReginCd page={} totalCount={} rows={}", pageNo, page.totalCount(), page.rows().size());
        return page;
    }

    static Page parsePage(String body) {
        JsonNode root = OpenApiHttp.json(body);
        JsonNode list = root.path("StanReginCd");
        long totalCount = 0;
        List<Row> rows = new ArrayList<>();
        for (JsonNode node : list) {
            JsonNode head = node.path("head");
            if (!head.isMissingNode()) {
                for (JsonNode h : head) {
                    if (h.has("totalCount")) {
                        totalCount = h.path("totalCount").asLong();
                    }
                    JsonNode result = h.path("RESULT");
                    if (!result.isMissingNode()) {
                        String code = result.path("resultCode").asText("");
                        if (!code.isEmpty() && !"INFO-0".equals(code)) {
                            throw new IllegalStateException("StanReginCd status " + code + ": "
                                    + result.path("resultMsg").asText(""));
                        }
                    }
                }
            }
            JsonNode rowArray = node.path("row");
            if (rowArray.isArray()) {
                for (JsonNode r : rowArray) {
                    rows.add(new Row(
                            text(r, "region_cd"),
                            text(r, "sido_cd"),
                            text(r, "sgg_cd"),
                            text(r, "umd_cd"),
                            text(r, "ri_cd"),
                            text(r, "locatadd_nm"),
                            text(r, "locallow_nm"),
                            text(r, "locathigh_cd"),
                            r.hasNonNull("locat_order") ? r.path("locat_order").asInt() : null,
                            text(r, "locat_rm"),
                            text(r, "adpt_de")));
                }
            }
        }
        return new Page(totalCount, rows);
    }

    private static String text(JsonNode n, String field) {
        JsonNode v = n.path(field);
        return v.isMissingNode() || v.isNull() ? "" : v.asText("").trim();
    }

    public record Page(long totalCount, List<Row> rows) {}

    public record Row(String regionCd, String sidoCd, String sggCd, String umdCd, String riCd,
                      String locataddNm, String locallowNm, String locathighCd, Integer locatOrder,
                      String locatRm, String adptDe) {}
}

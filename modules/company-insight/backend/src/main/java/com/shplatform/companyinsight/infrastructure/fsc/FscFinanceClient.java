package com.shplatform.companyinsight.infrastructure.fsc;

import com.fasterxml.jackson.databind.JsonNode;
import com.shplatform.companyinsight.infrastructure.openapi.OpenApiHttp;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 금융위원회 기업 재무정보 OpenAPI 클라이언트 (요약재무제표 V2). */
@Component
public class FscFinanceClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    private final String baseUrl;
    private final String serviceKey;

    public FscFinanceClient(
            @Value("${data-go-kr.base-url:https://apis.data.go.kr}") String baseUrl,
            @Value("${data-go-kr.service-key:}") String serviceKey) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.serviceKey = serviceKey;
    }

    public boolean isConfigured() {
        return serviceKey != null && !serviceKey.isBlank();
    }

    /**
     * 법인등록번호/사업연도로 요약재무제표를 조회한다.
     *
     * @param crno 법인등록번호 13자리
     * @param bizYear 사업연도 4자리
     * @return 조회된 재무제표 행 목록
     */
    public FetchResult fetchSummary(String crno, String bizYear) {
        if (!isConfigured()) {
            throw new IllegalStateException("DATA_GO_KR_SERVICE_KEY not configured");
        }
        String url = baseUrl + "/1160100/service/GetFinaStatInfoService_V2/getSummFinaStat_V2"
                + "?pageNo=1&numOfRows=100&resultType=json"
                + "&crno=" + URLEncoder.encode(crno, StandardCharsets.UTF_8)
                + "&bizYear=" + URLEncoder.encode(bizYear, StandardCharsets.UTF_8)
                + "&serviceKey=" + URLEncoder.encode(serviceKey, StandardCharsets.UTF_8);
        JsonNode root = OpenApiHttp.json(OpenApiHttp.get(url, TIMEOUT));
        JsonNode response = root.path("response");
        String resultCode = response.path("header").path("resultCode").asText("");
        if (!resultCode.isEmpty() && !"00".equals(resultCode) && !"0".equals(resultCode)) {
            throw new IllegalStateException("FSC resultCode " + resultCode);
        }
        JsonNode body = response.path("body");
        int totalCount = body.path("totalCount").asInt(0);
        JsonNode itemNode = body.path("items").path("item");
        List<Row> rows = new ArrayList<>();
        int index = 0;
        if (itemNode.isArray()) {
            for (JsonNode item : itemNode) rows.add(toRow(crno, bizYear, index++, item));
        } else if (itemNode.isObject()) {
            rows.add(toRow(crno, bizYear, index, itemNode));
        }
        return new FetchResult(totalCount, rows);
    }

    private Row toRow(String crno, String bizYear, int index, JsonNode item) {
        String basDt = item.path("basDt").asText("");
        String fnclDcd = item.path("fnclDcd").asText("");
        String key = (crno + "-" + bizYear + "-" + basDt + "-" + fnclDcd).replaceAll("[^A-Za-z0-9-]", "");
        if (key.length() > 120) key = key.substring(0, 120);
        if (parsedFieldsEmpty(basDt, fnclDcd)) key = crno + "-" + bizYear + "-" + index;
        return new Row(key, item.toString());
    }

    private boolean parsedFieldsEmpty(String basDt, String fnclDcd) {
        return basDt.isEmpty() && fnclDcd.isEmpty();
    }

    public record FetchResult(int totalCount, List<Row> rows) {}

    public record Row(String snapshotKey, String payloadJson) {}
}

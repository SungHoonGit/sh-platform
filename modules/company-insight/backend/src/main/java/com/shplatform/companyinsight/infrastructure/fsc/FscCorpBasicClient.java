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

/** 금융위원회 기업기본정보 OpenAPI 클라이언트 (기업개요조회 V2). */
@Component
public class FscCorpBasicClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    private final String baseUrl;
    private final String serviceKey;

    public FscCorpBasicClient(
            @Value("${data-go-kr.base-url:https://apis.data.go.kr}") String baseUrl,
            @Value("${data-go-kr.service-key:}") String serviceKey) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.serviceKey = serviceKey;
    }

    public boolean isConfigured() {
        return serviceKey != null && !serviceKey.isBlank();
    }

    /**
     * 법인등록번호 또는 법인명으로 기업 개요를 조회한다.
     *
     * @param crno 법인등록번호 13자리(없으면 corpNm 사용)
     * @param corpNm 법인명(없으면 crno 사용)
     * @return 기업 개요 목록
     */
    public List<OutlineRow> fetchOutline(String crno, String corpNm) {
        if (!isConfigured()) {
            throw new IllegalStateException("DATA_GO_KR_SERVICE_KEY not configured");
        }
        StringBuilder url = new StringBuilder(baseUrl)
                .append("/1160100/service/GetCorpBasicInfoService_V2/getCorpOutline_V2")
                .append("?pageNo=1&numOfRows=10&resultType=json")
                .append("&serviceKey=").append(URLEncoder.encode(serviceKey, StandardCharsets.UTF_8));
        if (crno != null && !crno.isBlank()) {
            url.append("&crno=").append(URLEncoder.encode(crno.trim(), StandardCharsets.UTF_8));
        }
        if (corpNm != null && !corpNm.isBlank()) {
            url.append("&corpNm=").append(URLEncoder.encode(corpNm.trim(), StandardCharsets.UTF_8));
        }
        JsonNode root = OpenApiHttp.json(OpenApiHttp.get(url.toString(), TIMEOUT));
        JsonNode response = root.path("response");
        String resultCode = response.path("header").path("resultCode").asText("");
        if (!resultCode.isEmpty() && !"00".equals(resultCode) && !"0".equals(resultCode)) {
            throw new IllegalStateException("FSC corp basic resultCode " + resultCode);
        }
        JsonNode itemNode = response.path("body").path("items").path("item");
        List<OutlineRow> rows = new ArrayList<>();
        if (itemNode.isArray()) {
            for (JsonNode item : itemNode) rows.add(toRow(item));
        } else if (itemNode.isObject()) {
            rows.add(toRow(itemNode));
        }
        return rows;
    }

    private OutlineRow toRow(JsonNode item) {
        return new OutlineRow(
                text(item, "crno"),
                text(item, "corpNm"),
                text(item, "enpRprFnm"),
                text(item, "bzno"),
                text(item, "enpEstbDt"),
                text(item, "sicNm"),
                text(item, "enpMainBizNm"),
                text(item, "enpEmpeCnt"),
                text(item, "enpBsadr"),
                text(item, "enpDtadr"),
                text(item, "enpOzpno"),
                item.toString());
    }

    private String text(JsonNode n, String field) {
        JsonNode v = n.path(field);
        return v.isMissingNode() || v.isNull() ? "" : v.asText("").trim();
    }

    public record OutlineRow(
            String crno,
            String corpNm,
            String representativeName,
            String bizNo,
            String establishedDate,
            String industryName,
            String mainBusiness,
            String employeeCount,
            String baseAddress,
            String detailAddress,
            String postalCode,
            String rawJson) {}
}

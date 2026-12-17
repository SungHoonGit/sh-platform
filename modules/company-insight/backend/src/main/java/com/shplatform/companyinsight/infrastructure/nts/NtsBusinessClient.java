package com.shplatform.companyinsight.infrastructure.nts;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shplatform.companyinsight.infrastructure.openapi.OpenApiHttp;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 국세청 사업자등록정보 상태조회 OpenAPI 클라이언트 (POST 전용, 1회 최대 100건). */
@Component
public class NtsBusinessClient {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    private final String odcloudBaseUrl;
    private final String serviceKey;

    public NtsBusinessClient(
            @Value("${data-go-kr.odcloud-base-url:https://api.odcloud.kr}") String odcloudBaseUrl,
            @Value("${data-go-kr.service-key:}") String serviceKey) {
        this.odcloudBaseUrl = odcloudBaseUrl.replaceAll("/+$", "");
        this.serviceKey = serviceKey;
    }

    public boolean isConfigured() {
        return serviceKey != null && !serviceKey.isBlank();
    }

    /**
     * 사업자등록번호 목록의 상태를 조회한다.
     *
     * @param bizNos 하이픈 없는 10자리 사업자등록번호(최대 100건)
     * @return 조회 결과 행 목록
     */
    public List<StatusRow> fetchStatus(List<String> bizNos) {
        if (!isConfigured()) {
            throw new IllegalStateException("DATA_GO_KR_SERVICE_KEY not configured");
        }
        if (bizNos.isEmpty()) return List.of();
        if (bizNos.size() > 100) {
            throw new IllegalArgumentException("NTS status accepts at most 100 biz numbers per call");
        }
        String url = odcloudBaseUrl + "/api/nts-businessman/v1/status?returnType=JSON"
                + "&serviceKey=" + URLEncoder.encode(serviceKey, StandardCharsets.UTF_8);
        String body;
        try {
            body = MAPPER.writeValueAsString(Map.of("b_no", bizNos));
        } catch (Exception e) {
            throw new IllegalStateException("NTS request build failed");
        }
        JsonNode root = OpenApiHttp.json(OpenApiHttp.postJson(url, body, TIMEOUT));
        List<StatusRow> rows = new ArrayList<>();
        for (JsonNode n : root.path("data")) {
            rows.add(new StatusRow(
                    n.path("b_no").asText(""),
                    n.path("b_stt").asText(""),
                    n.path("b_stt_cd").asText(""),
                    n.path("tax_type").asText(""),
                    n.path("tax_type_cd").asText(""),
                    n.path("end_dt").asText(""),
                    n.path("tax_type_change_dt").asText(""),
                    n.path("invoice_apply_dt").asText(""),
                    n.path("utcc_yn").asText(""),
                    n.path("rbf_tax_type").asText(""),
                    n.path("rbf_tax_type_cd").asText(""),
                    n.toString()));
        }
        return rows;
    }

    public record StatusRow(
            String bizNo,
            String bStt,
            String bSttCd,
            String taxType,
            String taxTypeCd,
            String endDt,
            String taxTypeChangeDt,
            String invoiceApplyDt,
            String utccYn,
            String rbfTaxType,
            String rbfTaxTypeCd,
            String rawJson) {}
}

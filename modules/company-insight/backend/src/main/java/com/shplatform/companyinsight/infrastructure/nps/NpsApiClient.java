package com.shplatform.companyinsight.infrastructure.nps;

import com.fasterxml.jackson.databind.JsonNode;
import com.shplatform.companyinsight.infrastructure.openapi.OpenApiHttp;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 국민연금공단 국민연금 가입 사업장 내역 odcloud OpenAPI 클라이언트.
 * 데이터셋(15083277)은 월별 uddi 가 늘어나므로 미설정 시 OAS 문서에서 최신 스냅샷을 자동 선택한다.
 */
@Component
public class NpsApiClient {

    private static final String DATASET_PATH = "15083277/v1/";
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final String odcloudBaseUrl;
    private final String serviceKey;
    private final String configuredUddi;
    private final String oasUrl;
    private volatile String cachedUddi;

    public NpsApiClient(
            @Value("${data-go-kr.odcloud-base-url:https://api.odcloud.kr}") String odcloudBaseUrl,
            @Value("${data-go-kr.service-key:}") String serviceKey,
            @Value("${data-go-kr.nps-uddi:}") String configuredUddi,
            @Value("${data-go-kr.nps-oas-url:https://infuser.odcloud.kr/oas/docs?namespace=15083277/v1}") String oasUrl) {
        this.odcloudBaseUrl = odcloudBaseUrl.replaceAll("/+$", "");
        this.serviceKey = serviceKey;
        this.configuredUddi = configuredUddi == null ? "" : configuredUddi.trim();
        this.oasUrl = oasUrl;
    }

    public boolean isConfigured() {
        return serviceKey != null && !serviceKey.isBlank();
    }

    /** 최신 월별 uddi 경로를 반환한다(환경변수 우선, 없으면 OAS에서 최신 날짜 선택). */
    public String resolveUddi() {
        if (!configuredUddi.isEmpty()) {
            return configuredUddi.startsWith("uddi:") ? configuredUddi : "uddi:" + configuredUddi;
        }
        String cached = cachedUddi;
        if (cached != null) return cached;
        synchronized (this) {
            if (cachedUddi != null) return cachedUddi;
            JsonNode root = OpenApiHttp.json(OpenApiHttp.get(oasUrl, TIMEOUT));
            String bestPath = null;
            String bestDesc = "";
            Iterator<Map.Entry<String, JsonNode>> paths = root.path("paths").fields();
            while (paths.hasNext()) {
                Map.Entry<String, JsonNode> entry = paths.next();
                String path = entry.getKey();
                if (!path.contains(DATASET_PATH + "uddi:")) continue;
                String desc = entry.getValue().path("get").path("description").asText("");
                if (bestPath == null || desc.compareTo(bestDesc) > 0) {
                    bestPath = path;
                    bestDesc = desc;
                }
            }
            if (bestPath == null) {
                throw new IllegalStateException("NPS OpenAPI uddi not found in OAS");
            }
            cachedUddi = bestPath.substring(bestPath.indexOf(DATASET_PATH) + DATASET_PATH.length());
            return cachedUddi;
        }
    }

    /** 최근 월별 uddi 경로를 최신순으로 반환한다(연도별 이력 동기화용). */
    public List<UddiMonth> resolveUddiHistory(int months) {
        int limit = Math.max(1, Math.min(months, 36));
        List<UddiMonth> result = new ArrayList<>();
        try {
            JsonNode root = OpenApiHttp.json(OpenApiHttp.get(oasUrl, TIMEOUT));
            Iterator<Map.Entry<String, JsonNode>> paths = root.path("paths").fields();
            while (paths.hasNext()) {
                Map.Entry<String, JsonNode> entry = paths.next();
                String path = entry.getKey();
                if (!path.contains(DATASET_PATH + "uddi:")) continue;
                String desc = entry.getValue().path("get").path("description").asText("");
                String uddi = path.substring(path.indexOf(DATASET_PATH) + DATASET_PATH.length());
                result.add(new UddiMonth(uddi, desc, parseRef(desc)));
            }
        } catch (RuntimeException ex) {
            if (result.isEmpty() && configuredUddi.isEmpty()) throw ex;
        }
        result.sort(Comparator.comparing(UddiMonth::description, Comparator.reverseOrder()));
        if (result.isEmpty() && !configuredUddi.isEmpty()) {
            result.add(new UddiMonth(configuredUddi.startsWith("uddi:") ? configuredUddi : "uddi:" + configuredUddi, "", null));
        }
        return result.stream().limit(limit).toList();
    }

    /**
     * 사업자등록번호(6자리)로 특정 월의 사업장 행을 조회한다.
     *
     * @param uddi 월별 uddi
     * @param bizNo 사업자등록번호
     * @return 조회된 사업장 행 목록
     */
    public List<NpsRow> fetchByBizNo(String uddi, String bizNo) {
        if (!isConfigured()) {
            throw new IllegalStateException("DATA_GO_KR_SERVICE_KEY not configured");
        }
        if (bizNo == null || bizNo.isBlank()) return List.of();
        String condKey = URLEncoder.encode("cond[사업자등록번호::EQ]", StandardCharsets.UTF_8);
        String url = odcloudBaseUrl + "/api/" + DATASET_PATH + uddi
                + "?page=1&perPage=1000&returnType=JSON"
                + "&" + condKey + "=" + URLEncoder.encode(bizNo.trim(), StandardCharsets.UTF_8)
                + "&serviceKey=" + URLEncoder.encode(serviceKey, StandardCharsets.UTF_8);
        JsonNode root = OpenApiHttp.json(OpenApiHttp.get(url, TIMEOUT));
        List<NpsRow> rows = new ArrayList<>();
        for (JsonNode row : root.path("data")) {
            rows.add(toRow(row, uddi));
        }
        return rows;
    }

    private String parseRef(String desc) {
        if (desc == null) return null;
        String d = digits(desc);
        return d != null && d.length() >= 6 ? d.substring(0, 6) : null;
    }

    /**
     * 한 페이지를 조회한다.
     *
     * @param uddi uddi 식별자(uddi:...)
     * @param page 페이지 번호(1부터)
     * @param perPage 페이지당 건수
     * @return 추출된 사업장 행과 전체 건수
     */
    public PageResult fetchPage(String uddi, int page, int perPage) {
        if (!isConfigured()) {
            throw new IllegalStateException("DATA_GO_KR_SERVICE_KEY not configured");
        }
        String url = odcloudBaseUrl + "/api/" + DATASET_PATH + uddi
                + "?page=" + page + "&perPage=" + perPage + "&returnType=JSON"
                + "&serviceKey=" + URLEncoder.encode(serviceKey, StandardCharsets.UTF_8);
        JsonNode root = OpenApiHttp.json(OpenApiHttp.get(url, TIMEOUT));
        long totalCount = root.path("totalCount").asLong(0);
        List<NpsRow> rows = new ArrayList<>();
        for (JsonNode row : root.path("data")) {
            rows.add(toRow(row, uddi));
        }
        return new PageResult(rows, totalCount);
    }

    private NpsRow toRow(JsonNode row, String sourceName) {
        String bizNo = digits(find(row, "사업자등록번호", "bzowrrgstno", "bizno"));
        String name = text(find(row, "사업장명", "wkplnm", "workplacename"));
        String address = text(find(row, "사업장도로명상세주소", "wkplroadnmdtlddaddr",
                "사업장지번상세주소", "wkplltnodtlddaddr", "사업장주소", "address"));
        String ref = digits(find(row, "자료생성년월", "datacrtym"));
        if (ref == null || ref.length() < 6) ref = null;
        String legalCode = digits(find(row, "고객법정동주소코드", "법정동주소코드", "legalcode"));
        if (legalCode != null && legalCode.length() != 10) legalCode = null;
        return new NpsRow(
                bizNo,
                name,
                address,
                digits(find(row, "우편번호", "zip")),
                legalCode,
                toInt(find(row, "가입자수", "jnngpcnt")),
                toLong(find(row, "당월고지금액", "crrmmntcamt")),
                toInt(find(row, "신규취득자수", "nwacqzrcnt")),
                toInt(find(row, "상실가입자수", "lssjnngpcnt")),
                ref,
                truncate(sourceName, 255));
    }

    private String find(JsonNode row, String... candidates) {
        Iterator<Map.Entry<String, JsonNode>> fields = row.fields();
        List<Map.Entry<String, JsonNode>> entries = new ArrayList<>();
        while (fields.hasNext()) entries.add(fields.next());
        for (String candidate : candidates) {
            for (Map.Entry<String, JsonNode> e : entries) {
                if (normalizeKey(e.getKey()).equals(candidate)) return e.getValue().asText("");
            }
        }
        for (String candidate : candidates) {
            for (Map.Entry<String, JsonNode> e : entries) {
                if (normalizeKey(e.getKey()).contains(candidate)) return e.getValue().asText("");
            }
        }
        return null;
    }

    private String normalizeKey(String key) {
        return key == null ? "" : key.toLowerCase().replaceAll("[\\s_]", "");
    }

    private String text(String v) { return v == null ? "" : v.trim(); }

    private String digits(String v) {
        if (v == null) return null;
        String d = v.replaceAll("[^0-9]", "");
        return d.isEmpty() ? null : d;
    }

    private Integer toInt(String v) {
        try {
            String d = digits(v);
            return d == null ? null : Integer.parseInt(d);
        } catch (Exception e) {
            return null;
        }
    }

    private Long toLong(String v) {
        try {
            String d = digits(v);
            return d == null ? null : Long.parseLong(d);
        } catch (Exception e) {
            return null;
        }
    }

    private String truncate(String v, int max) {
        return v == null ? null : (v.length() > max ? v.substring(0, max) : v);
    }

    public record UddiMonth(String uddi, String description, String referenceYyyymm) {}

    public record PageResult(List<NpsRow> rows, long totalCount) {}

    public record NpsRow(
            String bizNo,
            String workplaceName,
            String addressText,
            String postalCode,
            String legalCode,
            Integer subscriberCount,
            Long monthlyCharge,
            Integer newJoinCount,
            Integer lostJoinCount,
            String referenceYyyymm,
            String sourceFileName) {}
}

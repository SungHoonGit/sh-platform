package com.shplatform.companyinsight.infrastructure.opendart;

import com.fasterxml.jackson.databind.JsonNode;
import com.shplatform.companyinsight.infrastructure.openapi.OpenApiHttp;
import java.io.ByteArrayInputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** OpenDART corpCode mapping and company basic info client. */
@Component
public class OpenDartClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(60);
    private static final long CORP_CODE_CACHE_TTL_MS = 10 * 60_000L;

    private final String baseUrl;
    private final String apiKey;
    private volatile List<CorpCodeEntry> corpCodeCache;
    private volatile long corpCodeCacheAtMillis;

    public OpenDartClient(
            @Value("${opendart.base-url:https://opendart.fss.or.kr}") String baseUrl,
            @Value("${opendart.api-key:}") String apiKey) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.apiKey = apiKey;
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    public List<CorpCodeEntry> findCorpCodes(Set<String> normalizedNames) {
        if (!isConfigured()) {
            throw new IllegalStateException("OPENDART_API_KEY not configured");
        }
        if (normalizedNames == null || normalizedNames.isEmpty()) return List.of();
        return allCorpCodes().stream()
                .filter(entry -> normalizedNames.contains(normalizeName(entry.corpName())))
                .toList();
    }

    private synchronized List<CorpCodeEntry> allCorpCodes() {
        long now = System.currentTimeMillis();
        if (corpCodeCache == null || now - corpCodeCacheAtMillis > CORP_CODE_CACHE_TTL_MS) {
            String url = baseUrl + "/api/corpCode.xml?crtfc_key="
                    + URLEncoder.encode(apiKey, StandardCharsets.UTF_8);
            corpCodeCache = parseAllCorpCodes(OpenApiHttp.getBytes(url, TIMEOUT));
            corpCodeCacheAtMillis = System.currentTimeMillis();
        }
        return corpCodeCache;
    }

    public CompanyInfo fetchCompany(String corpCode) {
        if (!isConfigured()) {
            throw new IllegalStateException("OPENDART_API_KEY not configured");
        }
        String url = baseUrl + "/api/company.json?crtfc_key="
                + URLEncoder.encode(apiKey, StandardCharsets.UTF_8)
                + "&corp_code=" + URLEncoder.encode(corpCode, StandardCharsets.UTF_8);
        JsonNode root = OpenApiHttp.json(OpenApiHttp.get(url, TIMEOUT));
        String status = root.path("status").asText("");
        if (!"000".equals(status)) {
            throw new IllegalStateException("OpenDART status " + status);
        }
        return new CompanyInfo(
                text(root, "corp_code"),
                text(root, "corp_name"),
                text(root, "stock_code"),
                text(root, "ceo_nm"),
                text(root, "corp_cls"),
                text(root, "jurir_no"),
                text(root, "bizr_no"),
                text(root, "adres"),
                text(root, "induty_code"),
                text(root, "est_dt"),
                root.toString());
    }

    static List<CorpCodeEntry> parseCorpCodes(byte[] zipBytes, Set<String> normalizedNames) {
        return parseAllCorpCodes(zipBytes).stream()
                .filter(entry -> normalizedNames.contains(normalizeName(entry.corpName())))
                .toList();
    }

    static List<CorpCodeEntry> parseAllCorpCodes(byte[] zipBytes) {
        List<CorpCodeEntry> found = new ArrayList<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry = null;
            while ((entry = zip.getNextEntry()) != null) {
                if (!entry.isDirectory()) break;
            }
            if (entry == null) {
                throw new IllegalStateException("OpenDART corpCode response is not a zip");
            }
            XMLInputFactory factory = XMLInputFactory.newInstance();
            factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
            factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
            XMLStreamReader reader = factory.createXMLStreamReader(zip, "UTF-8");
            String corpCode = null;
            String corpName = null;
            String stockCode = "";
            String modifyDate = "";
            while (reader.hasNext()) {
                int event = reader.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    String tag = reader.getLocalName();
                    switch (tag) {
                        case "list" -> {
                            corpCode = null;
                            corpName = null;
                            stockCode = "";
                            modifyDate = "";
                        }
                        case "corp_code" -> corpCode = readText(reader);
                        case "corp_name" -> corpName = readText(reader);
                        case "stock_code" -> stockCode = readText(reader);
                        case "modify_date" -> modifyDate = readText(reader);
                        default -> { }
                    }
                } else if (event == XMLStreamConstants.END_ELEMENT && "list".equals(reader.getLocalName())) {
                    if (corpCode != null && corpName != null) {
                        found.add(new CorpCodeEntry(corpCode, corpName, stockCode.trim(), modifyDate.trim()));
                    }
                }
            }
            reader.close();
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("OpenDART corpCode parse failed");
        }
        return found;
    }

    public static String normalizeName(String value) {
        if (value == null) return "";
        String s = value.toLowerCase(Locale.ROOT)
                .replace("㈜", "")
                .replaceAll("\\(주\\)|\\(유\\)|\\(사\\)|\\(재\\)|\\(합\\)|\\(자\\)", "")
                .replace("주식회사", "")
                .replace("유한회사", "")
                .replace("합자회사", "")
                .replace("재단법인", "")
                .replace("사단법인", "");
        return s.replaceAll("\\s+", "").replaceAll("[()\\[\\]{}\\-_/.,·&]", "");
    }

    private static String readText(XMLStreamReader reader) throws XMLStreamException {
        return reader.getElementText().trim();
    }

    private static String text(JsonNode n, String field) {
        JsonNode v = n.path(field);
        return v.isMissingNode() || v.isNull() ? "" : v.asText("").trim();
    }

    public record CorpCodeEntry(String corpCode, String corpName, String stockCode, String modifyDate) {}

    public record CompanyInfo(
            String corpCode,
            String corpName,
            String stockCode,
            String ceoName,
            String corpClass,
            String jurirNo,
            String bizrNo,
            String address,
            String industryCode,
            String establishedDate,
            String rawJson) {}
}

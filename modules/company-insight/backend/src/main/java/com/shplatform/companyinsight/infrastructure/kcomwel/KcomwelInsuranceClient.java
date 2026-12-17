package com.shplatform.companyinsight.infrastructure.kcomwel;

import com.shplatform.companyinsight.infrastructure.openapi.OpenApiHttp;
import java.io.StringReader;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/** 근로복지공단 고용/산재보험 현황정보 OpenAPI 클라이언트 (XML 응답). */
@Component
public class KcomwelInsuranceClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    private final String baseUrl;
    private final String serviceKey;

    public KcomwelInsuranceClient(
            @Value("${data-go-kr.base-url:https://apis.data.go.kr}") String baseUrl,
            @Value("${data-go-kr.service-key:}") String serviceKey) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.serviceKey = serviceKey;
    }

    public boolean isConfigured() {
        return serviceKey != null && !serviceKey.isBlank();
    }

    /**
     * 사업자등록번호와 보험구분으로 사업장 현황을 조회한다.
     *
     * @param bizNo 하이픈 없는 10자리 사업자등록번호
     * @param insuranceType "1" 산재보험, "2" 고용보험
     * @return 사업장 현황 목록(없으면 빈 목록)
     */
    public List<StatusItem> fetch(String bizNo, String insuranceType) {
        if (!isConfigured()) {
            throw new IllegalStateException("DATA_GO_KR_SERVICE_KEY not configured");
        }
        String url = baseUrl + "/B490001/gySjbPstateInfoService/getGySjBoheomBsshItem"
                + "?pageNo=1&numOfRows=10"
                + "&serviceKey=" + URLEncoder.encode(serviceKey, StandardCharsets.UTF_8)
                + "&v_saeopjaDrno=" + URLEncoder.encode(bizNo, StandardCharsets.UTF_8)
                + "&opaBoheomFg=" + URLEncoder.encode(insuranceType, StandardCharsets.UTF_8);
        return parseXml(OpenApiHttp.getXml(url, TIMEOUT));
    }

    static List<StatusItem> parseXml(String xml) {
        Document doc = parseDocument(xml);
        String resultCode = firstText(doc, "resultCode");
        if (!resultCode.isEmpty() && !"00".equals(resultCode)) {
            throw new IllegalStateException("KCOMWEL resultCode " + resultCode + " " + firstText(doc, "resultMsg"));
        }
        List<StatusItem> items = new ArrayList<>();
        NodeList nodes = doc.getElementsByTagName("item");
        for (int i = 0; i < nodes.getLength(); i++) {
            if (!(nodes.item(i) instanceof Element el)) continue;
            items.add(new StatusItem(
                    childText(el, "saeopjaDrno"),
                    childText(el, "opaBoheomFg"),
                    childText(el, "saeopjangNm"),
                    childText(el, "sangsiInwonCnt"),
                    childText(el, "addr"),
                    childText(el, "post"),
                    childText(el, "seongripDt"),
                    childText(el, "gyEopjongCd"),
                    childText(el, "gyEopjongNm"),
                    childText(el, "sjEopjongCd"),
                    childText(el, "sjEopjongNm"),
                    childText(el, "saeopFg")));
        }
        return items;
    }

    private static Document parseDocument(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            return factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
        } catch (Exception ex) {
            throw new IllegalStateException("KCOMWEL XML parse failed");
        }
    }

    private static String firstText(Document doc, String tag) {
        NodeList list = doc.getElementsByTagName(tag);
        return list.getLength() == 0 ? "" : list.item(0).getTextContent().trim();
    }

    private static String childText(Element el, String tag) {
        NodeList children = el.getElementsByTagName(tag);
        return children.getLength() == 0 ? "" : children.item(0).getTextContent().trim();
    }

    public record StatusItem(
            String bizNo,
            String insuranceType,
            String workplaceName,
            String permanentCount,
            String address,
            String postalCode,
            String establishedDate,
            String employmentIndustryCd,
            String employmentIndustryName,
            String accidentIndustryCd,
            String accidentIndustryName,
            String joinType) {}
}

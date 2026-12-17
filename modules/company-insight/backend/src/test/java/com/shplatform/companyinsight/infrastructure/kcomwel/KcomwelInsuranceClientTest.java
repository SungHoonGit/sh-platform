package com.shplatform.companyinsight.infrastructure.kcomwel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class KcomwelInsuranceClientTest {

    @Test
    void parseXmlMapsItemFields() {
        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <response>
                  <header><resultCode>00</resultCode><resultMsg>NORMAL SERVICE.</resultMsg></header>
                  <body>
                    <items>
                      <item>
                        <saeopjaDrno>1234567890</saeopjaDrno>
                        <opaBoheomFg>2</opaBoheomFg>
                        <saeopjangNm>테스트사업장</saeopjangNm>
                        <sangsiInwonCnt>271</sangsiInwonCnt>
                        <addr>강원 원주시 우산공단길 10</addr>
                        <post>26336</post>
                        <seongripDt>19950701</seongripDt>
                        <gyEopjongCd>28519</gyEopjongCd>
                        <gyEopjongNm>기타 가정용 전기기기 제조업</gyEopjongNm>
                        <sjEopjongCd>28519</sjEopjongCd>
                        <sjEopjongNm>기타 가정용 전기기기 제조업</sjEopjongNm>
                        <saeopFg>1</saeopFg>
                      </item>
                    </items>
                    <totalCount>1</totalCount>
                  </body>
                </response>
                """;

        List<KcomwelInsuranceClient.StatusItem> items = KcomwelInsuranceClient.parseXml(xml);

        assertThat(items).containsExactly(new KcomwelInsuranceClient.StatusItem(
                "1234567890", "2", "테스트사업장", "271", "강원 원주시 우산공단길 10", "26336",
                "19950701", "28519", "기타 가정용 전기기기 제조업", "28519", "기타 가정용 전기기기 제조업", "1"));
    }

    @Test
    void parseXmlThrowsOnErrorResultCode() {
        String xml = """
                <response><header><resultCode>30</resultCode><resultMsg>SERVICE ERROR</resultMsg></header></response>
                """;

        assertThatThrownBy(() -> KcomwelInsuranceClient.parseXml(xml))
                .isInstanceOf(IllegalStateException.class);
    }
}

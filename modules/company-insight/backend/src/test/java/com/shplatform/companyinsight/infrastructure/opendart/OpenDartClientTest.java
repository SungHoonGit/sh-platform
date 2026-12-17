package com.shplatform.companyinsight.infrastructure.opendart;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;

class OpenDartClientTest {

    @Test
    void normalizeNameStripsLegalSuffixesAndPunctuation() {
        assertThat(OpenDartClient.normalizeName("주식회사 테스트(유)")).isEqualTo("테스트");
        assertThat(OpenDartClient.normalizeName("(주)테스트")).isEqualTo("테스트");
        assertThat(OpenDartClient.normalizeName("테스트 주식회사")).isEqualTo("테스트");
        assertThat(OpenDartClient.normalizeName(null)).isEmpty();
    }

    @Test
    void parseCorpCodesFindsOnlyMatchedNames() throws Exception {
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<result><list><corp_code>00126380</corp_code><corp_name>테스트</corp_name>"
                + "<stock_code>005930</stock_code><modify_date>20260101</modify_date></list>"
                + "<list><corp_code>00000001</corp_code><corp_name>다른회사</corp_name>"
                + "<stock_code> </stock_code><modify_date>20250101</modify_date></list></result>";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("CORPCODE.xml"));
            zip.write(xml.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }

        List<OpenDartClient.CorpCodeEntry> found =
                OpenDartClient.parseCorpCodes(out.toByteArray(), Set.of("테스트"));

        assertThat(found).containsExactly(
                new OpenDartClient.CorpCodeEntry("00126380", "테스트", "005930", "20260101"));
    }
}

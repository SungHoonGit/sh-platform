package com.shplatform.companyinsight.domain.region;

import static org.assertj.core.api.Assertions.assertThat;

import com.shplatform.companyinsight.infrastructure.region.LegalDistrictEntity;
import java.util.List;
import org.junit.jupiter.api.Test;

class LegalDistrictAddressParserTest {

    private static LegalDistrictEntity district(String regionCd, String sido, String sgg, String umd, String ri,
                                                String fullName, String lowName) {
        return new LegalDistrictEntity(regionCd, sido, sgg, umd, ri, fullName, lowName, "0000000000", 1, "", "");
    }

    private final LegalDistrictAddressParser parser = new LegalDistrictAddressParser(List.of(
            district("1100000000", "11", "000", "000", "00", "서울특별시", "서울특별시"),
            district("1168000000", "11", "680", "000", "00", "서울특별시 강남구", "강남구"),
            district("1168010100", "11", "680", "101", "00", "서울특별시 강남구 역삼동", "역삼동"),
            district("1168010300", "11", "680", "103", "00", "서울특별시 강남구 대치동", "대치동")));

    @Test
    void parseRoadAddressWithReferenceDong() {
        var parsed = parser.parse("서울특별시 강남구 테헤란로 152 (역삼동, 강남파이낸스센터)");

        assertThat(parsed).isPresent();
        assertThat(parsed.get().legalCode()).isEqualTo("1168010100");
        assertThat(parsed.get().level()).isEqualTo("EMD");
    }

    @Test
    void parseJibunAddress() {
        var parsed = parser.parse("서울특별시 강남구 대치동 123-4");

        assertThat(parsed).isPresent();
        assertThat(parsed.get().legalCode()).isEqualTo("1168010300");
    }

    @Test
    void parseFallsBackToSggWithoutDong() {
        var parsed = parser.parse("서울특별시 강남구 테헤란로 152");

        assertThat(parsed).isPresent();
        assertThat(parsed.get().legalCode()).isEqualTo("1168000000");
        assertThat(parsed.get().level()).isEqualTo("SGG");
    }

    @Test
    void parseReturnsEmptyForUnknown() {
        assertThat(parser.parse("없는주소 123")).isEmpty();
        assertThat(parser.parse("")).isEmpty();
        assertThat(parser.parse(null)).isEmpty();
    }
}

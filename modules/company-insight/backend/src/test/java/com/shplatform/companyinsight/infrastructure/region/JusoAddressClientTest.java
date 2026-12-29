package com.shplatform.companyinsight.infrastructure.region;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class JusoAddressClientTest {

    @Test
    void parseAdmCdFromSuccessBody() {
        String body = """
                {"results":{"common":{"errorCode":"0","errorMessage":"정상","totalCount":"1"},
                 "juso":[{"admCd":"1111011900","roadAddr":"서울특별시 중구 세종대로 209","zipNo":"03171"}]}}
                """;

        assertThat(JusoAddressClient.parseAdmCd(body)).contains("1111011900");
    }

    @Test
    void parseAdmCdEmptyOnError() {
        String body = """
                {"results":{"common":{"errorCode":"E0001","errorMessage":"승인되지 않은 KEY 입니다."},"juso":[]}}
                """;

        assertThat(JusoAddressClient.parseAdmCd(body)).isEmpty();
    }
}

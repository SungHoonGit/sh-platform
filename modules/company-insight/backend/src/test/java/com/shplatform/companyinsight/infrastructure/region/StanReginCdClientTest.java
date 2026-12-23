package com.shplatform.companyinsight.infrastructure.region;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class StanReginCdClientTest {

    @Test
    void parsePageExtractsTotalCountAndRows() {
        String body = """
                {"StanReginCd":[
                  {"head":[{"totalCount":15},{"numOfRows":"3","pageNo":"1","type":"JSON"},
                    {"RESULT":{"resultCode":"INFO-0","resultMsg":"NOMAL SERVICE"}}]},
                  {"row":[
                    {"region_cd":"1168010100","sido_cd":"11","sgg_cd":"680","umd_cd":"101","ri_cd":"00",
                     "locatjumin_cd":"1168010100","locatjijuk_cd":"1168010100",
                     "locatadd_nm":"서울특별시 강남구 역삼동","locat_order":1,"locat_rm":"",
                     "locathigh_cd":"1168000000","locallow_nm":"역삼동","adpt_de":""},
                    {"region_cd":"1168010300","sido_cd":"11","sgg_cd":"680","umd_cd":"103","ri_cd":"00",
                     "locatjumin_cd":"1168010300","locatjijuk_cd":"1168010300",
                     "locatadd_nm":"서울특별시 강남구 대치동","locat_order":3,"locat_rm":"",
                     "locathigh_cd":"1168000000","locallow_nm":"대치동","adpt_de":"20200101"}
                  ]}
                ]}
                """;

        StanReginCdClient.Page page = StanReginCdClient.parsePage(body);

        assertThat(page.totalCount()).isEqualTo(15);
        assertThat(page.rows()).hasSize(2);
        StanReginCdClient.Row first = page.rows().get(0);
        assertThat(first.regionCd()).isEqualTo("1168010100");
        assertThat(first.sidoCd()).isEqualTo("11");
        assertThat(first.sggCd()).isEqualTo("680");
        assertThat(first.umdCd()).isEqualTo("101");
        assertThat(first.riCd()).isEqualTo("00");
        assertThat(first.locataddNm()).isEqualTo("서울특별시 강남구 역삼동");
        assertThat(first.locallowNm()).isEqualTo("역삼동");
        assertThat(first.locathighCd()).isEqualTo("1168000000");
        assertThat(first.locatOrder()).isEqualTo(1);
        assertThat(page.rows().get(1).adptDe()).isEqualTo("20200101");
    }

    @Test
    void parsePageThrowsOnErrorResult() {
        String body = """
                {"StanReginCd":[{"head":[{"totalCount":0},
                  {"RESULT":{"resultCode":"ERROR-500","resultMsg":"SERVICE ERROR"}}]}]}
                """;

        assertThatThrownBy(() -> StanReginCdClient.parsePage(body))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ERROR-500");
    }
}

package com.shplatform.companyinsight.domain.registry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.shplatform.companyinsight.infrastructure.region.LegalDistrictEntity;
import com.shplatform.companyinsight.infrastructure.region.LegalDistrictRepository;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

@ExtendWith(MockitoExtension.class)
class RegistryImportServiceImplTest {

    @Mock
    private JdbcTemplate jdbc;

    @Mock
    private LegalDistrictRepository districtRepository;

    @TempDir
    Path tempDir;

    private static LegalDistrictEntity district(String regionCd, String sido, String sgg, String umd, String ri,
                                                String fullName, String lowName) {
        return new LegalDistrictEntity(regionCd, sido, sgg, umd, ri, fullName, lowName, "0000000000", 1, "", "");
    }

    @Test
    void runImportKcomwelCreatesBusinessAndEstablishments() throws Exception {
        String csv = String.join("\n",
                "연번,보험구분,사업장명,사업장우편번호,사업장주소,고용보험 업종코드,고용보험 업종명,상시근로자수,성립일자,사업장관리번호,미사용11,미사용12,미사용13,사업자등록번호",
                "1,0,테스트상사,1234,서울특별시 강남구 역삼동 123,62010,소프트웨어,10,2020-01-02,MGMT1,x,x,x,1112223334",
                "2,0,테스트상사,01234,서울특별시 강남구 역삼동 124,62010,소프트웨어,5,2020-01-02,MGMT2,x,x,x,1112223334",
                "3,0,무번호상사,04524,서울특별시 강남구 대치동 1,62010,소프트웨어,3,2021-01-01,,x,x,x,",
                "4,0,테스트상사,01234,서울특별시 강남구 대치동 9,62010,소프트웨어,7,2020-01-02,MGMT1,x,x,x,1112223334",
                "");
        Path file = tempDir.resolve("kcomwel.csv");
        Files.writeString(file, csv, StandardCharsets.UTF_8);

        when(districtRepository.findAll()).thenReturn(List.of(
                district("1100000000", "11", "000", "000", "00", "서울특별시", "서울특별시"),
                district("1168000000", "11", "680", "000", "00", "서울특별시 강남구", "강남구"),
                district("1168010100", "11", "680", "101", "00", "서울특별시 강남구 역삼동", "역삼동"),
                district("1168010300", "11", "680", "103", "00", "서울특별시 강남구 대치동", "대치동")));
        when(jdbc.batchUpdate(anyString(), any(List.class))).thenAnswer(inv -> {
            List<?> args = inv.getArgument(1);
            int[] counts = new int[args.size()];
            java.util.Arrays.fill(counts, 1);
            return counts;
        });
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(0);

        RegistryImportServiceImpl service = new RegistryImportServiceImpl(jdbc, districtRepository);
        RegistryImportService.ImportResult result = service.runImport("KCOMWEL_FILE", List.of(file));

        assertThat(result.rows()).isEqualTo(4);
        assertThat(result.saved()).isEqualTo(3);
        assertThat(result.businessesCreated()).isEqualTo(1);
        assertThat(result.skipped()).isEqualTo(0);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Object[]>> captor = ArgumentCaptor.forClass(List.class);
        org.mockito.Mockito.verify(jdbc, org.mockito.Mockito.atLeast(2)).batchUpdate(anyString(), captor.capture());
        List<Object[]> estArgs = captor.getAllValues().stream()
                .filter(list -> !list.isEmpty() && list.get(0) instanceof Object[])
                .filter(list -> ((Object[]) list.get(0)).length == 17)
                .findFirst()
                .orElseThrow();
        assertThat(estArgs).hasSize(3);
        // MGMT1은 마지막 행(대치동)으로 병합됨: legal_code는 인자 인덱스 6
        assertThat(estArgs.get(0)[6]).isEqualTo("1168010300");
        assertThat(estArgs.get(0)[12]).isEqualTo("62010");
        assertThat(estArgs.get(2)[1]).isNull();
    }
}

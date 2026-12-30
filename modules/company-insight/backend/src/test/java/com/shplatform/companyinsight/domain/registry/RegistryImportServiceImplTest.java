package com.shplatform.companyinsight.domain.registry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.shplatform.companyinsight.infrastructure.registry.BusinessRepository;
import com.shplatform.companyinsight.infrastructure.registry.EstablishmentEntity;
import com.shplatform.companyinsight.infrastructure.registry.EstablishmentRepository;
import com.shplatform.companyinsight.infrastructure.registry.EstablishmentSourceRepository;
import com.shplatform.companyinsight.infrastructure.region.LegalDistrictEntity;
import com.shplatform.companyinsight.infrastructure.region.LegalDistrictRepository;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RegistryImportServiceImplTest {

    @Mock
    private BusinessRepository businessRepository;

    @Mock
    private EstablishmentRepository establishmentRepository;

    @Mock
    private EstablishmentSourceRepository sourceRepository;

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
        when(businessRepository.findByBizNoIn(any())).thenReturn(List.of());
        when(businessRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(establishmentRepository.findBySourceSystemAndSourceKeyIn(any(), any())).thenReturn(List.of());
        when(establishmentRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(sourceRepository.findBySourceSystemAndSourceKeyIn(any(), any())).thenReturn(List.of());
        when(sourceRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        RegistryImportServiceImpl service = new RegistryImportServiceImpl(
                businessRepository, establishmentRepository, sourceRepository, districtRepository);
        RegistryImportService.ImportResult result = service.runImport("KCOMWEL_FILE", List.of(file));

        assertThat(result.rows()).isEqualTo(4);
        assertThat(result.saved()).isEqualTo(3);
        assertThat(result.businessesCreated()).isEqualTo(1);
        assertThat(result.skipped()).isEqualTo(0);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Iterable<EstablishmentEntity>> captor = ArgumentCaptor.forClass(Iterable.class);
        org.mockito.Mockito.verify(establishmentRepository).saveAll(captor.capture());
        List<EstablishmentEntity> saved = new ArrayList<>();
        captor.getValue().forEach(saved::add);
        assertThat(saved).hasSize(3);
        assertThat(saved.get(0).getLegalCode()).isEqualTo("1168010300");
        assertThat(saved.get(0).getInternalIndustryCode()).isEqualTo("62010");
        assertThat(saved.get(2).getBizNo()).isNull();
    }
}

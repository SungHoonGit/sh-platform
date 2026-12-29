package com.shplatform.companyinsight.domain.company;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shplatform.common.exception.BusinessException;
import com.shplatform.companyinsight.infrastructure.address.CompanyAddressEntity;
import com.shplatform.companyinsight.infrastructure.address.CompanyAddressRepository;
import com.shplatform.companyinsight.infrastructure.company.CompanyEntity;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import com.shplatform.companyinsight.infrastructure.kcomwel.EmploymentInsuranceEntity;
import com.shplatform.companyinsight.infrastructure.kcomwel.EmploymentInsuranceRepository;
import com.shplatform.companyinsight.infrastructure.nps.NpsWorkplaceMonthlyEntity;
import com.shplatform.companyinsight.infrastructure.nps.NpsWorkplaceMonthlyRepository;
import com.shplatform.companyinsight.infrastructure.snapshot.SourceSnapshotEntity;
import com.shplatform.companyinsight.infrastructure.snapshot.SourceSnapshotRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CompanyServiceImplTest {

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyAddressRepository addressRepository;

    @Mock
    private NpsWorkplaceMonthlyRepository npsRepository;

    @Mock
    private SourceSnapshotRepository snapshotRepository;

    @Mock
    private EmploymentInsuranceRepository insuranceRepository;

    @Mock
    private com.shplatform.companyinsight.infrastructure.region.RegionStatRepository regionStatRepository;

    @InjectMocks
    private CompanyServiceImpl service;

    @Test
    void mapPointsMapsRowsAndClampsLimit() {
        when(companyRepository.findMapPoints(37.0, 126.0, 38.0, 128.0, 500))
                .thenReturn(List.<Object[]>of(new Object[] {
                        1L, "테스트회사", new BigDecimal("37.5000000"), new BigDecimal("127.0000000"), "서울시  중구",
                        "ACTIVE", "소프트웨어", 120
                }));

        List<CompanyService.CompanyMapPoint> points = service.mapPoints(37.0, 126.0, 38.0, 128.0, 1000);

        assertThat(points).containsExactly(
                new CompanyService.CompanyMapPoint(1L, "테스트회사", 37.5, 127.0, "서울시  중구", "서울시중구",
                        "ACTIVE", "소프트웨어", 120));
    }

    @Test
    void mapPointsClampsMinimumLimit() {
        when(companyRepository.findMapPoints(37.0, 126.0, 38.0, 128.0, 1)).thenReturn(List.of());

        assertThat(service.mapPoints(37.0, 126.0, 38.0, 128.0, 0)).isEmpty();
        verify(companyRepository).findMapPoints(37.0, 126.0, 38.0, 128.0, 1);
    }

    @Test
    void mapClustersUsesSidoLevelAtLowZoom() {
        when(companyRepository.findLegalClusters(37.0, 126.0, 38.0, 128.0, 2, "00000000"))
                .thenReturn(List.<Object[]>of(new Object[] {
                        "11", new java.math.BigInteger("1200"), new BigDecimal("37.5665"), new BigDecimal("126.9780"), "서울특별시"
                }));

        List<CompanyService.CompanyMapCluster> clusters = service.mapClusters(37.0, 126.0, 38.0, 128.0, 7);

        assertThat(clusters).containsExactly(
                new CompanyService.CompanyMapCluster("SIDO", "11", "서울특별시", 1200L, 37.5665, 126.9780));
    }

    @Test
    void mapClustersUsesSggAndEmdLevels() {
        when(companyRepository.findLegalClusters(37.0, 126.0, 38.0, 128.0, 5, "00000"))
                .thenReturn(List.<Object[]>of(new Object[] {
                        "11680", 350L, new BigDecimal("37.5173"), new BigDecimal("127.0475"), "강남구"
                }));
        when(companyRepository.findLegalClusters(37.0, 126.0, 38.0, 128.0, 8, "00"))
                .thenReturn(List.<Object[]>of(new Object[] {
                        "11680101", 42L, new BigDecimal("37.4955"), new BigDecimal("127.0334"), "역삼동"
                }));

        assertThat(service.mapClusters(37.0, 126.0, 38.0, 128.0, 10)).containsExactly(
                new CompanyService.CompanyMapCluster("SGG", "11680", "강남구", 350L, 37.5173, 127.0475));
        assertThat(service.mapClusters(37.0, 126.0, 38.0, 128.0, 13)).containsExactly(
                new CompanyService.CompanyMapCluster("EMD", "11680101", "역삼동", 42L, 37.4955, 127.0334));
    }

    @Test
    void mapClustersPrefersPrecomputedStats() {
        when(regionStatRepository.countByLevel("SIDO")).thenReturn(1L);
        when(regionStatRepository.findByLevelWithinBounds("SIDO", 37.0, 38.0, 126.0, 128.0))
                .thenReturn(List.of(new com.shplatform.companyinsight.infrastructure.region.RegionStatEntity(
                        "SIDO", "11", "서울특별시", 14922L, new BigDecimal("37.5300935"), new BigDecimal("126.9928202"))));

        List<CompanyService.CompanyMapCluster> clusters = service.mapClusters(37.0, 126.0, 38.0, 128.0, 7);

        assertThat(clusters).containsExactly(
                new CompanyService.CompanyMapCluster("SIDO", "11", "서울특별시", 14922L, 37.5300935, 126.9928202));
        verify(companyRepository, org.mockito.Mockito.never()).findLegalClusters(
                org.mockito.ArgumentMatchers.anyDouble(), org.mockito.ArgumentMatchers.anyDouble(),
                org.mockito.ArgumentMatchers.anyDouble(), org.mockito.ArgumentMatchers.anyDouble(),
                org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void searchMapPointsByNameUsesCompanyIds() {
        CompanyEntity company = mock(CompanyEntity.class);
        when(company.getId()).thenReturn(1L);
        when(company.getDisplayName()).thenReturn("삼성전자");
        when(company.getBizNo()).thenReturn("1248100998");
        when(company.getCompanyStatus()).thenReturn("ACTIVE");
        when(company.getIndustryName()).thenReturn("반도체");
        when(companyRepository.findByDisplayNameContainingIgnoreCaseOrderByDisplayNameAsc(
                "삼성", org.springframework.data.domain.PageRequest.of(0, 500))).thenReturn(List.of(company));
        when(companyRepository.findMapPointsByCompanyIds(List.of(1L)))
                .thenReturn(List.<Object[]>of(new Object[] {
                        1L, "삼성전자", new BigDecimal("37.5"), new BigDecimal("127.0"), "경기 수원시",
                        "ACTIVE", "반도체", 5000
                }));

        List<CompanyService.CompanyMapPoint> points = service.searchMapPoints("삼성", "NAME", 500);

        assertThat(points).containsExactly(
                new CompanyService.CompanyMapPoint(1L, "삼성전자", 37.5, 127.0, "경기 수원시", "경기수원시",
                        "ACTIVE", "반도체", 5000));
    }

    @Test
    void searchAllMergesCompanyFieldFinders() {
        CompanyEntity byName = mock(CompanyEntity.class);
        when(byName.getId()).thenReturn(2L);
        when(byName.getDisplayName()).thenReturn("이너인포");
        when(byName.getBizNo()).thenReturn("1111111111");
        when(byName.getCompanyStatus()).thenReturn("ACTIVE");
        when(byName.getIndustryName()).thenReturn("소프트웨어");
        CompanyEntity byBiz = mock(CompanyEntity.class);
        when(byBiz.getId()).thenReturn(1L);
        when(byBiz.getDisplayName()).thenReturn("가나다");
        when(byBiz.getBizNo()).thenReturn("1111111111");
        when(byBiz.getCompanyStatus()).thenReturn("ACTIVE");
        when(byBiz.getIndustryName()).thenReturn("서비스");
        when(companyRepository.findByDisplayNameContainingIgnoreCaseOrderByDisplayNameAsc(
                "111", org.springframework.data.domain.PageRequest.of(0, 50))).thenReturn(List.of(byName));
        when(companyRepository.findByBizNoContainingOrderByDisplayNameAsc(
                "111", org.springframework.data.domain.PageRequest.of(0, 50))).thenReturn(List.of(byBiz, byName));
        when(companyRepository.findByIndustryNameContainingIgnoreCaseOrderByDisplayNameAsc(
                "111", org.springframework.data.domain.PageRequest.of(0, 50))).thenReturn(List.of());
        when(companyRepository.searchByAddressText(
                org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyInt())).thenReturn(List.of());

        List<CompanyService.CompanySummary> result = service.search("111", "ALL", 50);

        assertThat(result.stream().map(CompanyService.CompanySummary::id).toList()).containsExactly(1L, 2L);
    }

    @Test
    void searchReturnsEmptyForBlankKeyword() {
        assertThat(service.search("  ", 10)).isEmpty();
    }

    @Test
    void searchPassesDigitsExtractedFromKeyword() {
        when(companyRepository.searchCompanies("123-45", "12345", "ALL",
                org.springframework.data.domain.PageRequest.of(0, 10))).thenReturn(List.of());

        assertThat(service.search(" 123-45 ", 10)).isEmpty();
        verify(companyRepository).searchCompanies("123-45", "12345", "ALL",
                org.springframework.data.domain.PageRequest.of(0, 10));
    }

    @Test
    void searchNormalizesUnknownTypeToAll() {
        when(companyRepository.searchCompanies("삼성", "", "ALL",
                org.springframework.data.domain.PageRequest.of(0, 10))).thenReturn(List.of());

        assertThat(service.search("삼성", "unknown", 10)).isEmpty();
        verify(companyRepository).searchCompanies("삼성", "", "ALL",
                org.springframework.data.domain.PageRequest.of(0, 10));
    }

    @Test
    void searchMapPointsClampsLimitAndMapsRows() {
        when(companyRepository.searchMapPoints("삼성", "", "NAME", 500))
                .thenReturn(List.<Object[]>of(new Object[] {
                        1L, "삼성전자", new BigDecimal("37.5"), new BigDecimal("127.0"), "경기 수원시",
                        "ACTIVE", "반도체", 5000
                }));

        List<CompanyService.CompanyMapPoint> points = service.searchMapPoints("삼성", "name", 1000);

        assertThat(points).containsExactly(
                new CompanyService.CompanyMapPoint(1L, "삼성전자", 37.5, 127.0, "경기 수원시", "경기수원시",
                        "ACTIVE", "반도체", 5000));
    }

    @Test
    void getThrowsWhenNotFound() {
        when(companyRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(9L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void getReturnsAddressesTrendStatusAndFinancial() {
        CompanyEntity company = mock(CompanyEntity.class);
        when(company.getId()).thenReturn(1L);
        when(company.getDisplayName()).thenReturn("테스트회사");
        when(company.getBizNo()).thenReturn("1234567890");
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company));

        CompanyAddressEntity address = mock(CompanyAddressEntity.class);
        when(address.getAddressType()).thenReturn("WORKPLACE");
        when(address.getAddressText()).thenReturn("서울시 중구 세종대로 1");
        when(address.getPostalCode()).thenReturn("04524");
        when(address.getLatitude()).thenReturn(new BigDecimal("37.5"));
        when(address.getLongitude()).thenReturn(new BigDecimal("127.0"));
        when(address.getGeocodeSource()).thenReturn("NAVER");
        when(address.getIsPrimary()).thenReturn(true);
        when(addressRepository.findByCompanyIdOrderByIsPrimaryDescIdAsc(1L)).thenReturn(List.of(address));

        NpsWorkplaceMonthlyEntity may = mock(NpsWorkplaceMonthlyEntity.class);
        when(may.getReferenceYyyymm()).thenReturn("202610");
        when(may.getSubscriberCount()).thenReturn(10);
        NpsWorkplaceMonthlyEntity apr = mock(NpsWorkplaceMonthlyEntity.class);
        when(apr.getReferenceYyyymm()).thenReturn("202609");
        when(apr.getSubscriberCount()).thenReturn(8);
        NpsWorkplaceMonthlyEntity aprSecond = mock(NpsWorkplaceMonthlyEntity.class);
        when(aprSecond.getReferenceYyyymm()).thenReturn("202609");
        when(aprSecond.getSubscriberCount()).thenReturn(3);
        when(npsRepository.findTop60ByCompanyIdOrderByReferenceYyyymmDescIdDesc(1L))
                .thenReturn(List.of(may, apr, aprSecond));

        SourceSnapshotEntity nts = mock(SourceSnapshotEntity.class);
        when(nts.getPayloadJson()).thenReturn("{\"b_stt\":\"계속사업자\",\"tax_type\":\"일반과세자\",\"tax_type_cd\":\"01\"}");
        when(nts.getCollectedAt()).thenReturn(LocalDateTime.of(2026, 12, 1, 9, 0));
        when(snapshotRepository.findByCompanyIdAndSourceCodeOrderByCollectedAtDesc(1L, "NTS_BIZ_STATUS"))
                .thenReturn(List.of(nts));

        SourceSnapshotEntity fsc = mock(SourceSnapshotEntity.class);
        when(fsc.getSnapshotKey()).thenReturn("110111-2025-20250331-A");
        when(fsc.getPayloadJson()).thenReturn("{\"bizYear\":\"2025\",\"fnclDcdNm\":\"재무상태표\",\"basDt\":\"20250331\",\"enpSaleAmt\":\"1000\"}");
        when(fsc.getCollectedAt()).thenReturn(LocalDateTime.of(2026, 12, 2, 9, 0));
        when(snapshotRepository.findByCompanyIdAndSourceCodeOrderByCollectedAtDesc(1L, "FSC_FINANCE"))
                .thenReturn(List.of(fsc));

        EmploymentInsuranceEntity insurance = mock(EmploymentInsuranceEntity.class);
        when(insurance.getInsuranceType()).thenReturn("2");
        when(insurance.getWorkplaceName()).thenReturn("테스트사업장");
        when(insurance.getPermanentCount()).thenReturn(12);
        when(insuranceRepository.findByCompanyIdOrderByInsuranceTypeAsc(1L)).thenReturn(List.of(insurance));

        CompanyService.CompanyDetail detail = service.get(1L);

        assertThat(detail.addresses()).containsExactly(
                new CompanyService.CompanyAddressView("WORKPLACE", "서울시 중구 세종대로 1", null, "04524", 37.5, 127.0, "NAVER", true));
        assertThat(detail.employmentTrend()).containsExactly(
                new CompanyService.EmploymentPoint("202610", null, 10, null, null, null),
                new CompanyService.EmploymentPoint("202609", null, 11, null, null, null));
        assertThat(detail.businessStatus().status()).isEqualTo("계속사업자");
        assertThat(detail.businessStatus().taxType()).isEqualTo("일반과세자");
        assertThat(detail.financial().bizYear()).isEqualTo("2025");
        assertThat(detail.financial().fields()).containsEntry("enpSaleAmt", "1000");
        assertThat(detail.insuranceCoverage()).containsExactly(
                new CompanyService.InsuranceCoverage("2", "테스트사업장", 12, null, null, null));
    }

    @Test
    void getAddressesUsesLatestWorkplacesDeduplicatedAndPrimaryFirst() {
        CompanyEntity company = mock(CompanyEntity.class);
        when(company.getId()).thenReturn(1L);
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company));

        CompanyAddressEntity stored = mock(CompanyAddressEntity.class);
        when(stored.getAddressType()).thenReturn("WORKPLACE");
        when(stored.getAddressText()).thenReturn("서울시 중구 세종대로 1");
        when(stored.getPostalCode()).thenReturn("04524");
        when(stored.getLatitude()).thenReturn(new BigDecimal("37.5"));
        when(stored.getLongitude()).thenReturn(new BigDecimal("127.0"));
        when(stored.getGeocodeSource()).thenReturn("NAVER");
        CompanyAddressEntity extra = mock(CompanyAddressEntity.class);
        when(extra.getAddressType()).thenReturn("WORKPLACE");
        when(extra.getAddressText()).thenReturn("부산시 해운대구 센텀중앙로 1");
        when(addressRepository.findByCompanyIdOrderByIsPrimaryDescIdAsc(1L)).thenReturn(List.of(extra, stored));

        NpsWorkplaceMonthlyEntity first = mock(NpsWorkplaceMonthlyEntity.class);
        when(first.getAddressText()).thenReturn("서울시 중구 세종대로 1");
        when(first.getWorkplaceName()).thenReturn("서울본사");
        when(first.getPostalCode()).thenReturn("04524");
        NpsWorkplaceMonthlyEntity duplicate = mock(NpsWorkplaceMonthlyEntity.class);
        when(duplicate.getAddressText()).thenReturn("서울시  중구  세종대로 1");
        NpsWorkplaceMonthlyEntity second = mock(NpsWorkplaceMonthlyEntity.class);
        when(second.getAddressText()).thenReturn("부산시 해운대구 센텀중앙로 1");
        when(second.getWorkplaceName()).thenReturn("부산지사");
        when(npsRepository.findLatestWorkplaces(1L)).thenReturn(List.of(first, duplicate, second));

        List<CompanyService.CompanyAddressView> addresses = service.get(1L).addresses();

        assertThat(addresses).containsExactly(
                new CompanyService.CompanyAddressView("WORKPLACE", "서울시 중구 세종대로 1", "서울본사", "04524",
                        37.5, 127.0, "NAVER", true),
                new CompanyService.CompanyAddressView("WORKPLACE", "부산시 해운대구 센텀중앙로 1", "부산지사", null,
                        null, null, null, false));
    }
}

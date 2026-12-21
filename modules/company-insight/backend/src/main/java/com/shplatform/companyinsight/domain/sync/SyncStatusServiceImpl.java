package com.shplatform.companyinsight.domain.sync;

import com.shplatform.companyinsight.infrastructure.address.CompanyAddressRepository;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import com.shplatform.companyinsight.infrastructure.ingestion.IngestionRunEntity;
import com.shplatform.companyinsight.infrastructure.ingestion.IngestionRunRepository;
import com.shplatform.companyinsight.infrastructure.nps.NpsWorkplaceMonthlyRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SyncStatusServiceImpl implements SyncStatusService {

    private static final List<StatusSpec> SPECS = List.of(
            new StatusSpec("OPENDART", "OpenDART 기업정보", "API_SYNC"),
            new StatusSpec("FSC_CORP_BASIC", "FSC 기업기본정보", "API_SYNC"),
            new StatusSpec("NTS_BIZ_STATUS", "국세청 사업자상태", "API_SYNC"),
            new StatusSpec("KCOMWEL", "고용/산재보험", "API_SYNC"),
            new StatusSpec("FSC_FINANCE", "FSC 재무제표", "API_SYNC"),
            new StatusSpec("NAVER_GEOCODING", "주소 지오코딩", "GEOCODE"),
            new StatusSpec("NPS_OPENAPI", "NPS 월별 이력", "HISTORY_SYNC"));

    private final CompanyRepository companyRepository;
    private final CompanyAddressRepository addressRepository;
    private final NpsWorkplaceMonthlyRepository npsRepository;
    private final IngestionRunRepository runRepository;
    private final int npsHistoryMonths;

    public SyncStatusServiceImpl(CompanyRepository companyRepository,
                                 CompanyAddressRepository addressRepository,
                                 NpsWorkplaceMonthlyRepository npsRepository,
                                 IngestionRunRepository runRepository,
                                 @Value("${company-insight.sync.nps-history-months:12}") int npsHistoryMonths) {
        this.companyRepository = companyRepository;
        this.addressRepository = addressRepository;
        this.npsRepository = npsRepository;
        this.runRepository = runRepository;
        this.npsHistoryMonths = npsHistoryMonths;
    }

    @Override
    public List<SourceStatus> statuses() {
        return SPECS.stream()
                .map(spec -> new SourceStatus(
                        spec.sourceCode(),
                        spec.label(),
                        pendingCount(spec.sourceCode()),
                        totalCount(spec.sourceCode()),
                        lastRun(spec)))
                .toList();
    }

    @Override
    public long pendingCount(String sourceCode) {
        return switch (sourceCode) {
            case "OPENDART" -> companyRepository.countOpenDartCandidates();
            case "FSC_CORP_BASIC" -> companyRepository.countProfileCandidates();
            case "NTS_BIZ_STATUS" -> companyRepository.countNtsCandidates();
            case "KCOMWEL" -> companyRepository.countInsuranceCandidates();
            case "FSC_FINANCE" -> companyRepository.countFinanceCandidates(
                    SyncStatusService.currentFinanceBizYear());
            case "NAVER_GEOCODING" -> addressRepository.countPendingGeocode();
            case "NPS_OPENAPI" -> npsRepository.countHistoryCandidates(npsHistoryMonths);
            default -> 0L;
        };
    }

    private long totalCount(String sourceCode) {
        return switch (sourceCode) {
            case "OPENDART", "FSC_CORP_BASIC" -> companyRepository.count();
            case "NTS_BIZ_STATUS", "KCOMWEL" -> companyRepository.countWithTenDigitBizNo();
            case "FSC_FINANCE" -> companyRepository.countWithCorpRegNo();
            case "NAVER_GEOCODING" -> addressRepository.count();
            case "NPS_OPENAPI" -> npsRepository.countHistoryTargets();
            default -> 0L;
        };
    }

    private LastRun lastRun(StatusSpec spec) {
        return runRepository
                .findFirstBySourceCodeAndRunTypeOrderByStartedAtDescIdDesc(spec.sourceCode(), spec.runType())
                .map(this::toLastRun)
                .orElse(null);
    }

    private LastRun toLastRun(IngestionRunEntity run) {
        return new LastRun(run.getRunType(), run.getStatus(), format(run.getStartedAt()),
                format(run.getEndedAt()), run.getTotalCount(), run.getSuccessCount(),
                run.getFailCount(), run.getMessage());
    }

    private String format(LocalDateTime value) {
        return value == null ? null : value.toString();
    }

    private record StatusSpec(String sourceCode, String label, String runType) {}
}

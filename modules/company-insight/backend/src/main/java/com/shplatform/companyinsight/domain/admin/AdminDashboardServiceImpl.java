package com.shplatform.companyinsight.domain.admin;

import com.shplatform.companyinsight.domain.sync.SyncStatusService;
import com.shplatform.companyinsight.infrastructure.address.CompanyAddressRepository;
import com.shplatform.companyinsight.infrastructure.company.CompanyRepository;
import com.shplatform.companyinsight.infrastructure.ingestion.IngestionRunEntity;
import com.shplatform.companyinsight.infrastructure.ingestion.IngestionRunRepository;
import com.shplatform.companyinsight.infrastructure.kcomwel.EmploymentInsuranceRepository;
import com.shplatform.companyinsight.infrastructure.nps.NpsWorkplaceMonthlyRepository;
import com.shplatform.companyinsight.infrastructure.snapshot.SourceSnapshotRepository;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AdminDashboardServiceImpl implements AdminDashboardService {

    private final CompanyRepository companyRepository;
    private final CompanyAddressRepository addressRepository;
    private final NpsWorkplaceMonthlyRepository npsRepository;
    private final SourceSnapshotRepository snapshotRepository;
    private final EmploymentInsuranceRepository insuranceRepository;
    private final IngestionRunRepository runRepository;
    private final SyncStatusService syncStatusService;

    public AdminDashboardServiceImpl(CompanyRepository companyRepository,
                                     CompanyAddressRepository addressRepository,
                                     NpsWorkplaceMonthlyRepository npsRepository,
                                     SourceSnapshotRepository snapshotRepository,
                                     EmploymentInsuranceRepository insuranceRepository,
                                     IngestionRunRepository runRepository,
                                     SyncStatusService syncStatusService) {
        this.companyRepository = companyRepository;
        this.addressRepository = addressRepository;
        this.npsRepository = npsRepository;
        this.snapshotRepository = snapshotRepository;
        this.insuranceRepository = insuranceRepository;
        this.runRepository = runRepository;
        this.syncStatusService = syncStatusService;
    }

    @Override
    public DashboardResponse dashboard() {
        Map<String, Long> snapshots = new HashMap<>();
        for (Object[] row : snapshotRepository.countGroupBySourceCode()) {
            snapshots.put((String) row[0], ((Number) row[1]).longValue());
        }
        DashboardSummary summary = new DashboardSummary(
                companyRepository.count(),
                companyRepository.countWithTenDigitBizNo(),
                companyRepository.countWithCorpRegNo(),
                companyRepository.countWithDartCorpCode(),
                companyRepository.countWithRepresentative(),
                npsRepository.count(),
                npsRepository.countDistinctCompanies(),
                npsRepository.countDistinctMonths(),
                npsRepository.findLatestReferenceYyyymm(),
                snapshots.getOrDefault("NTS_BIZ_STATUS", 0L),
                snapshots.getOrDefault("FSC_CORP_BASIC", 0L),
                snapshots.getOrDefault("FSC_FINANCE", 0L),
                snapshots.getOrDefault("OPENDART", 0L),
                insuranceRepository.count(),
                addressRepository.count(),
                addressRepository.countGeocoded(),
                addressRepository.countPendingGeocode(),
                runRepository.count());
        List<IngestionRunView> recent = runRepository.findTop20ByOrderByStartedAtDescIdDesc().stream()
                .limit(20)
                .map(this::toView)
                .toList();
        return new DashboardResponse(summary, syncStatusService.statuses(), recent);
    }

    @Override
    public PageView<IngestionRunView> runs(String source, String status, String q, int page, int size) {
        int pageNo = Math.max(0, page);
        int pageSize = Math.max(1, Math.min(size, 100));
        String sourceCode = normalizeUpper(source);
        String runStatus = normalizeUpper(status);
        String keyword = q == null ? "" : q.trim();
        Page<IngestionRunEntity> result = runRepository.search(sourceCode, runStatus, keyword,
                PageRequest.of(pageNo, pageSize));
        List<IngestionRunView> content = result.getContent().stream().map(this::toView).toList();
        return new PageView<>(content, result.getTotalElements(), pageNo, pageSize);
    }

    private IngestionRunView toView(IngestionRunEntity e) {
        return new IngestionRunView(e.getId(), e.getSourceCode(), e.getRunType(), e.getStatus(),
                format(e.getStartedAt()), format(e.getEndedAt()),
                e.getTotalCount(), e.getSuccessCount(), e.getFailCount(), e.getMessage());
    }

    private String format(LocalDateTime value) {
        return value == null ? null : value.toString();
    }

    private String normalizeUpper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }
}

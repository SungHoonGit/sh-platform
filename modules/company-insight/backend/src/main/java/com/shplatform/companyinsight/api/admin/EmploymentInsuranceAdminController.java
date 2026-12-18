package com.shplatform.companyinsight.api.admin;

import com.shplatform.common.dto.ApiResponse;
import com.shplatform.companyinsight.domain.sync.SyncRunService;
import com.shplatform.companyinsight.domain.kcomwel.EmploymentInsuranceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/employment-insurance")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin-EmploymentInsurance", description = "KCOMWEL employment/industrial accident insurance admin API")
public class EmploymentInsuranceAdminController {

    private final EmploymentInsuranceService employmentInsuranceService;
    private final SyncRunService syncRunService;

    public EmploymentInsuranceAdminController(EmploymentInsuranceService employmentInsuranceService,
                                              SyncRunService syncRunService) {
        this.employmentInsuranceService = employmentInsuranceService;
        this.syncRunService = syncRunService;
    }

    @PostMapping("/sync")
    @Operation(summary = "Sync KCOMWEL employment/industrial accident insurance status for companies")
    public ResponseEntity<ApiResponse<EmploymentInsuranceService.SyncResult>> sync(
            @RequestParam(name = "limit", required = false, defaultValue = "100") int limit) {
        return ResponseEntity.ok(ApiResponse.success(syncRunService.execute("KCOMWEL", "API_SYNC",
                () -> employmentInsuranceService.sync(limit),
                r -> new SyncRunService.RunCounts(r.companies(), r.rows(), r.failed(),
                        "unmatched=" + r.unmatched()))));
    }
}

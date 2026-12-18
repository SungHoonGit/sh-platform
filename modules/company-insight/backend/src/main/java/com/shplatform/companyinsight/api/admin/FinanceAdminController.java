package com.shplatform.companyinsight.api.admin;

import com.shplatform.common.dto.ApiResponse;
import com.shplatform.companyinsight.domain.sync.SyncRunService;
import com.shplatform.companyinsight.domain.fsc.FinanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/finance")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin-Finance", description = "FSC corporate finance admin API")
public class FinanceAdminController {

    private final FinanceService financeService;
    private final SyncRunService syncRunService;

    public FinanceAdminController(FinanceService financeService, SyncRunService syncRunService) {
        this.financeService = financeService;
        this.syncRunService = syncRunService;
    }

    @PostMapping("/sync")
    @Operation(summary = "Sync FSC summary financial statements for companies with corp reg number")
    public ResponseEntity<ApiResponse<FinanceService.SyncResult>> sync(
            @RequestParam("bizYear") String bizYear,
            @RequestParam(name = "limit", required = false, defaultValue = "50") int limit) {
        return ResponseEntity.ok(ApiResponse.success(syncRunService.execute("FSC_FINANCE", "API_SYNC",
                () -> financeService.syncFinance(bizYear, limit),
                r -> new SyncRunService.RunCounts(r.companies(), r.rows(), r.failed(),
                        "bizYear=" + bizYear))));
    }
}

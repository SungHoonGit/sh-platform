package com.shplatform.companyinsight.api.admin;

import com.shplatform.common.dto.ApiResponse;
import com.shplatform.companyinsight.domain.sync.SyncRunService;
import com.shplatform.companyinsight.domain.profile.CompanyProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/profiles")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin-Profile", description = "FSC company basic profile admin API")
public class CompanyProfileAdminController {

    private final CompanyProfileService companyProfileService;
    private final SyncRunService syncRunService;

    public CompanyProfileAdminController(CompanyProfileService companyProfileService, SyncRunService syncRunService) {
        this.companyProfileService = companyProfileService;
        this.syncRunService = syncRunService;
    }

    @PostMapping("/sync")
    @Operation(summary = "Sync FSC corporate outline (representative, founded date, corp reg no, industry)")
    public ResponseEntity<ApiResponse<CompanyProfileService.SyncResult>> sync(
            @RequestParam(name = "limit", required = false, defaultValue = "100") int limit) {
        return ResponseEntity.ok(ApiResponse.success(syncRunService.execute("FSC_CORP_BASIC", "API_SYNC",
                () -> companyProfileService.syncProfiles(limit),
                r -> new SyncRunService.RunCounts(r.requested(), r.matched(), r.failed(),
                        "unmatched=" + r.unmatched()))));
    }
}

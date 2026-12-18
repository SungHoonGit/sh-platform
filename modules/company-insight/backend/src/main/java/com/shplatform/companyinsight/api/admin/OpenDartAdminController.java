package com.shplatform.companyinsight.api.admin;

import com.shplatform.common.dto.ApiResponse;
import com.shplatform.companyinsight.domain.sync.SyncRunService;
import com.shplatform.companyinsight.domain.opendart.OpenDartProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/opendart")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin-OpenDART", description = "OpenDART company profile admin API")
public class OpenDartAdminController {

    private final OpenDartProfileService openDartProfileService;
    private final SyncRunService syncRunService;

    public OpenDartAdminController(OpenDartProfileService openDartProfileService, SyncRunService syncRunService) {
        this.openDartProfileService = openDartProfileService;
        this.syncRunService = syncRunService;
    }

    @PostMapping("/sync")
    @Operation(summary = "Enrich companies from OpenDART (biz no, corp reg no, CEO, founded date, corp code)")
    public ResponseEntity<ApiResponse<OpenDartProfileService.SyncResult>> sync(
            @RequestParam(name = "limit", required = false, defaultValue = "100") int limit) {
        return ResponseEntity.ok(ApiResponse.success(syncRunService.execute("OPENDART", "API_SYNC",
                () -> openDartProfileService.syncProfiles(limit),
                r -> new SyncRunService.RunCounts(r.requested(), r.updated(), r.failed(),
                        "matched=" + r.matched() + ", unmatched=" + r.unmatched()))));
    }
}

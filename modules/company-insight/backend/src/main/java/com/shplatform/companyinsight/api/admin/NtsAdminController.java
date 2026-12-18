package com.shplatform.companyinsight.api.admin;

import com.shplatform.common.dto.ApiResponse;
import com.shplatform.companyinsight.domain.sync.SyncRunService;
import com.shplatform.companyinsight.domain.nts.NtsStatusService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/nts")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin-NTS", description = "NTS business status admin API")
public class NtsAdminController {

    private final NtsStatusService ntsStatusService;
    private final SyncRunService syncRunService;

    public NtsAdminController(NtsStatusService ntsStatusService, SyncRunService syncRunService) {
        this.ntsStatusService = ntsStatusService;
        this.syncRunService = syncRunService;
    }

    @PostMapping("/sync")
    @Operation(summary = "Sync NTS business status for companies with biz number")
    public ResponseEntity<ApiResponse<NtsStatusService.SyncResult>> sync(
            @RequestParam(name = "limit", required = false, defaultValue = "100") int limit) {
        return ResponseEntity.ok(ApiResponse.success(syncRunService.execute("NTS_BIZ_STATUS", "API_SYNC",
                () -> ntsStatusService.syncStatus(limit),
                r -> new SyncRunService.RunCounts(r.requested(), r.saved(), r.failed(),
                        "unmatched=" + r.unmatched()))));
    }
}

package com.shplatform.companyinsight.api.admin;

import com.shplatform.common.dto.ApiResponse;
import com.shplatform.companyinsight.domain.sync.SyncRunService;
import com.shplatform.companyinsight.domain.sbiz.SbizStoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/sbiz")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin-SBIZ", description = "SBIZ store info admin API")
public class SbizAdminController {

    private final SbizStoreService sbizStoreService;
    private final SyncRunService syncRunService;

    public SbizAdminController(SbizStoreService sbizStoreService, SyncRunService syncRunService) {
        this.sbizStoreService = sbizStoreService;
        this.syncRunService = syncRunService;
    }

    @PostMapping("/sync")
    @Operation(summary = "Sync SBIZ stores within bounding box")
    public ResponseEntity<ApiResponse<SbizStoreService.SyncResult>> sync(
            @RequestParam("swLat") double swLat,
            @RequestParam("swLng") double swLng,
            @RequestParam("neLat") double neLat,
            @RequestParam("neLng") double neLng,
            @RequestParam(name = "maxRows", required = false, defaultValue = "1000") int maxRows) {
        return ResponseEntity.ok(ApiResponse.success(syncRunService.execute("SBIZ_STORE", "API_SYNC",
                () -> sbizStoreService.syncArea(swLat, swLng, neLat, neLng, maxRows),
                r -> new SyncRunService.RunCounts(r.total(), r.inserted(), r.failed(),
                        "updated=" + r.updated()))));
    }
}

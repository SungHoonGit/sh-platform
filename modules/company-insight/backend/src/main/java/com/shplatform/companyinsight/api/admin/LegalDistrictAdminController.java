package com.shplatform.companyinsight.api.admin;

import com.shplatform.common.dto.ApiResponse;
import com.shplatform.companyinsight.domain.region.LegalDistrictService;
import com.shplatform.companyinsight.domain.sync.SyncRunService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/regions")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin-Region", description = "Legal district code master admin API")
public class LegalDistrictAdminController {

    private final LegalDistrictService legalDistrictService;
    private final SyncRunService syncRunService;

    public LegalDistrictAdminController(LegalDistrictService legalDistrictService, SyncRunService syncRunService) {
        this.legalDistrictService = legalDistrictService;
        this.syncRunService = syncRunService;
    }

    @PostMapping("/sync")
    @Operation(summary = "Sync legal district codes from StanReginCd (행정표준코드 법정동코드)")
    public ResponseEntity<ApiResponse<LegalDistrictService.SyncResult>> sync() {
        return ResponseEntity.ok(ApiResponse.success(syncRunService.execute("LEGAL_DISTRICT", "API_SYNC",
                legalDistrictService::syncAll,
                r -> new SyncRunService.RunCounts(r.requested(), r.saved(), 0, "pages=" + r.pages()))));
    }

    @GetMapping("/search")
    @Operation(summary = "Search legal districts by address name")
    public ResponseEntity<ApiResponse<List<LegalDistrictService.LegalDistrictView>>> search(
            @RequestParam(name = "q", required = false, defaultValue = "") String q,
            @RequestParam(name = "limit", required = false, defaultValue = "50") int limit) {
        return ResponseEntity.ok(ApiResponse.success(legalDistrictService.search(q, limit)));
    }
}

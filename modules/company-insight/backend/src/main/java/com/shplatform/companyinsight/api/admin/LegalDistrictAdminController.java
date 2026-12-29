package com.shplatform.companyinsight.api.admin;

import com.shplatform.common.dto.ApiResponse;
import com.shplatform.companyinsight.domain.region.LegalCodeMappingService;
import com.shplatform.companyinsight.domain.region.LegalDistrictService;
import com.shplatform.companyinsight.domain.region.RegionStatsService;
import com.shplatform.companyinsight.domain.sync.SyncRunService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.HttpStatus;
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
    private final LegalCodeMappingService legalCodeMappingService;
    private final RegionStatsService regionStatsService;
    private final SyncRunService syncRunService;

    public LegalDistrictAdminController(LegalDistrictService legalDistrictService,
                                        LegalCodeMappingService legalCodeMappingService,
                                        RegionStatsService regionStatsService,
                                        SyncRunService syncRunService) {
        this.legalDistrictService = legalDistrictService;
        this.legalCodeMappingService = legalCodeMappingService;
        this.regionStatsService = regionStatsService;
        this.syncRunService = syncRunService;
    }

    @PostMapping("/sync")
    @Operation(summary = "Sync legal district codes from StanReginCd (행정표준코드 법정동코드)")
    public ResponseEntity<ApiResponse<LegalDistrictService.SyncResult>> sync() {
        return ResponseEntity.ok(ApiResponse.success(syncRunService.execute("LEGAL_DISTRICT", "API_SYNC",
                legalDistrictService::syncAll,
                r -> new SyncRunService.RunCounts(r.requested(), r.saved(), 0, "pages=" + r.pages()))));
    }

    @PostMapping("/map-addresses")
    @Operation(summary = "Map company addresses to legal district codes (local parse + JUSO fallback)")
    public ResponseEntity<ApiResponse<LegalCodeMappingService.MapResult>> mapAddresses(
            @RequestParam(name = "limit", required = false, defaultValue = "20000") int limit,
            @RequestParam(name = "useJuso", required = false, defaultValue = "true") boolean useJuso) {
        return ResponseEntity.ok(ApiResponse.success(syncRunService.execute("LEGAL_DISTRICT", "LEGAL_MAPPING",
                () -> legalCodeMappingService.mapPending(limit, useJuso),
                r -> new SyncRunService.RunCounts(r.requested(), r.localMatched() + r.jusoMatched(), r.unmatched(),
                        "juso=" + r.jusoMatched()))));
    }

    @PostMapping("/map-addresses/async")
    @Operation(summary = "Start async legal-code mapping for all unmapped addresses")
    public ResponseEntity<ApiResponse<LegalCodeMappingService.MappingStatus>> startMapping(
            @RequestParam(name = "useJuso", required = false, defaultValue = "true") boolean useJuso) {
        try {
            return ResponseEntity.accepted().body(ApiResponse.success(legalCodeMappingService.startMapping(useJuso)));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("MAPPING_RUNNING", ex.getMessage()));
        }
    }

    @GetMapping("/map-addresses/status")
    @Operation(summary = "Get async legal-code mapping status")
    public ResponseEntity<ApiResponse<LegalCodeMappingService.MappingStatus>> mappingStatus() {
        return ResponseEntity.ok(ApiResponse.success(legalCodeMappingService.status()));
    }

    @PostMapping("/refresh-stats")
    @Operation(summary = "Recompute precomputed legal-region map aggregates (region_stats)")
    public ResponseEntity<ApiResponse<Integer>> refreshStats() {
        return ResponseEntity.ok(ApiResponse.success(syncRunService.execute("LEGAL_DISTRICT", "STATS_REFRESH",
                regionStatsService::refresh,
                inserted -> new SyncRunService.RunCounts(inserted, inserted, 0, "region_stats"))));
    }

    @GetMapping("/search")
    @Operation(summary = "Search legal districts by address name")
    public ResponseEntity<ApiResponse<List<LegalDistrictService.LegalDistrictView>>> search(
            @RequestParam(name = "q", required = false, defaultValue = "") String q,
            @RequestParam(name = "limit", required = false, defaultValue = "50") int limit) {
        return ResponseEntity.ok(ApiResponse.success(legalDistrictService.search(q, limit)));
    }
}

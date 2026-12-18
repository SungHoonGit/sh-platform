package com.shplatform.companyinsight.api.admin;

import com.shplatform.common.dto.ApiResponse;
import com.shplatform.companyinsight.domain.sync.SyncRunService;
import com.shplatform.companyinsight.domain.geocode.GeocodingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/addresses")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin-Address", description = "Address geocoding admin API")
public class AddressAdminController {

    private final GeocodingService geocodingService;
    private final SyncRunService syncRunService;

    public AddressAdminController(GeocodingService geocodingService, SyncRunService syncRunService) {
        this.geocodingService = geocodingService;
        this.syncRunService = syncRunService;
    }

    @PostMapping("/geocode")
    @Operation(summary = "Geocode pending company addresses (Naver Geocoding API)")
    public ResponseEntity<ApiResponse<GeocodingService.Result>> geocode(
            @RequestParam(name = "limit", required = false, defaultValue = "50") int limit) {
        return ResponseEntity.ok(ApiResponse.success(syncRunService.execute("NAVER_GEOCODING", "GEOCODE",
                () -> geocodingService.geocodePending(limit),
                r -> new SyncRunService.RunCounts(r.processed(), r.matched(), r.failed(),
                        "remaining=" + r.remaining() + ", approximate=" + r.approximate()))));
    }
}

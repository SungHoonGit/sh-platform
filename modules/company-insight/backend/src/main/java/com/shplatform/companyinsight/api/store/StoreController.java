package com.shplatform.companyinsight.api.store;

import com.shplatform.common.dto.ApiResponse;
import com.shplatform.companyinsight.domain.sbiz.SbizStoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stores")
@Tag(name = "Store", description = "SBIZ store map API")
public class StoreController {

    private final SbizStoreService sbizStoreService;

    public StoreController(SbizStoreService sbizStoreService) {
        this.sbizStoreService = sbizStoreService;
    }

    @GetMapping("/map")
    @Operation(summary = "Find SBIZ stores with coordinates within map bounds")
    public ResponseEntity<ApiResponse<List<SbizStoreService.StoreMapPoint>>> map(
            @RequestParam("swLat") double swLat,
            @RequestParam("swLng") double swLng,
            @RequestParam("neLat") double neLat,
            @RequestParam("neLng") double neLng,
            @RequestParam(name = "q", required = false, defaultValue = "") String q,
            @RequestParam(name = "limit", required = false, defaultValue = "200") int limit) {
        return ResponseEntity.ok(ApiResponse.success(
                sbizStoreService.mapPoints(swLat, swLng, neLat, neLng, q, limit)));
    }
}

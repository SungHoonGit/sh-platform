package com.shplatform.companyinsight.api.company;

import com.shplatform.common.dto.ApiResponse;
import com.shplatform.companyinsight.domain.company.CompanyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/companies")
@Tag(name = "Company", description = "Company search/detail API")
public class CompanyController {

    private final CompanyService companyService;

    public CompanyController(CompanyService companyService) {
        this.companyService = companyService;
    }

    @GetMapping
    @Operation(summary = "Search companies by name, business number, address, or industry")
    public ResponseEntity<ApiResponse<List<CompanyService.CompanySummary>>> search(
            @RequestParam(name = "q", required = false, defaultValue = "") String q,
            @RequestParam(name = "type", required = false, defaultValue = "ALL") String type,
            @RequestParam(name = "limit", required = false, defaultValue = "20") int limit) {
        return ResponseEntity.ok(ApiResponse.success(companyService.search(q, type, limit)));
    }

    @GetMapping("/map/search")
    @Operation(summary = "Search companies with coordinates for map markers")
    public ResponseEntity<ApiResponse<List<CompanyService.CompanyMapPoint>>> searchMap(
            @RequestParam(name = "q") String q,
            @RequestParam(name = "type", required = false, defaultValue = "ALL") String type,
            @RequestParam(name = "limit", required = false, defaultValue = "200") int limit) {
        return ResponseEntity.ok(ApiResponse.success(companyService.searchMapPoints(q, type, limit)));
    }

    @GetMapping("/map")
    @Operation(summary = "Find companies with coordinates within map bounds")
    public ResponseEntity<ApiResponse<List<CompanyService.CompanyMapPoint>>> map(
            @RequestParam(name = "swLat") double swLat,
            @RequestParam(name = "swLng") double swLng,
            @RequestParam(name = "neLat") double neLat,
            @RequestParam(name = "neLng") double neLng,
            @RequestParam(name = "limit", required = false, defaultValue = "200") int limit) {
        return ResponseEntity.ok(ApiResponse.success(companyService.mapPoints(swLat, swLng, neLat, neLng, limit)));
    }

    @GetMapping("/map/clusters")
    @Operation(summary = "Aggregate companies by legal district level for low-zoom map clusters")
    public ResponseEntity<ApiResponse<List<CompanyService.CompanyMapCluster>>> mapClusters(
            @RequestParam(name = "swLat") double swLat,
            @RequestParam(name = "swLng") double swLng,
            @RequestParam(name = "neLat") double neLat,
            @RequestParam(name = "neLng") double neLng,
            @RequestParam(name = "zoom", required = false, defaultValue = "7") int zoom) {
        return ResponseEntity.ok(ApiResponse.success(companyService.mapClusters(swLat, swLng, neLat, neLng, zoom)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get company detail")
    public ResponseEntity<ApiResponse<CompanyService.CompanyDetail>> get(@PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success(companyService.get(id)));
    }
}

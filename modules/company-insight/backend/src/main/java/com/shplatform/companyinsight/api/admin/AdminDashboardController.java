package com.shplatform.companyinsight.api.admin;

import com.shplatform.common.dto.ApiResponse;
import com.shplatform.companyinsight.domain.admin.AdminDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin-Dashboard", description = "Admin dashboard and sync run history API")
public class AdminDashboardController {

    private final AdminDashboardService service;

    public AdminDashboardController(AdminDashboardService service) {
        this.service = service;
    }

    @GetMapping("/dashboard")
    @Operation(summary = "Admin dashboard summary and recent sync runs")
    public ResponseEntity<ApiResponse<AdminDashboardService.DashboardResponse>> dashboard() {
        return ResponseEntity.ok(ApiResponse.success(service.dashboard()));
    }

    @GetMapping("/ingestion-runs")
    @Operation(summary = "Search sync run history")
    public ResponseEntity<ApiResponse<AdminDashboardService.PageView<AdminDashboardService.IngestionRunView>>> runs(
            @RequestParam(name = "source", required = false, defaultValue = "") String source,
            @RequestParam(name = "status", required = false, defaultValue = "") String status,
            @RequestParam(name = "q", required = false, defaultValue = "") String q,
            @RequestParam(name = "page", required = false, defaultValue = "0") int page,
            @RequestParam(name = "size", required = false, defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(service.runs(source, status, q, page, size)));
    }
}

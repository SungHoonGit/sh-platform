package com.shplatform.companyinsight.api.admin;

import com.shplatform.common.dto.ApiResponse;
import com.shplatform.companyinsight.domain.nps.NpsImportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/nps")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin-NPS", description = "NPS CSV import admin API")
public class NpsAdminController {

    private final NpsImportService npsImportService;

    public NpsAdminController(NpsImportService npsImportService) {
        this.npsImportService = npsImportService;
    }

    @PostMapping("/imports")
    @Operation(summary = "Import NPS workplace CSV from server local path")
    public ResponseEntity<ApiResponse<NpsImportService.ImportResult>> importCsv(
            @RequestParam("filePath") String filePath,
            @RequestParam("referenceYyyymm") String referenceYyyymm) {
        return ResponseEntity.ok(ApiResponse.success(npsImportService.importCsv(filePath, referenceYyyymm)));
    }

    @PostMapping("/api-sync")
    @Operation(summary = "Sync NPS workplaces from odcloud OpenAPI (latest monthly snapshot)")
    public ResponseEntity<ApiResponse<NpsImportService.ImportResult>> syncApi(
            @RequestParam(name = "maxRows", required = false, defaultValue = "1000") int maxRows) {
        return ResponseEntity.ok(ApiResponse.success(npsImportService.importApi(maxRows)));
    }

    @PostMapping("/history-sync")
    @Operation(summary = "Sync NPS monthly history for companies (per-company business number filter)")
    public ResponseEntity<ApiResponse<NpsImportService.ImportResult>> syncHistory(
            @RequestParam(name = "months", required = false, defaultValue = "12") int months,
            @RequestParam(name = "limit", required = false, defaultValue = "100") int limit) {
        return ResponseEntity.ok(ApiResponse.success(npsImportService.importHistory(months, limit)));
    }
}

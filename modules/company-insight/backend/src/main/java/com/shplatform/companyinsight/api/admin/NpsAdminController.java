package com.shplatform.companyinsight.api.admin;

import com.shplatform.common.dto.ApiResponse;
import com.shplatform.companyinsight.domain.nps.NpsImportService;
import com.shplatform.companyinsight.domain.sync.SyncRunService;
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
    private final SyncRunService syncRunService;

    public NpsAdminController(NpsImportService npsImportService, SyncRunService syncRunService) {
        this.npsImportService = npsImportService;
        this.syncRunService = syncRunService;
    }

    @PostMapping("/imports")
    @Operation(summary = "Import NPS workplace CSV from server local path")
    public ResponseEntity<ApiResponse<NpsImportService.ImportResult>> importCsv(
            @RequestParam("filePath") String filePath,
            @RequestParam("referenceYyyymm") String referenceYyyymm) {
        return ResponseEntity.ok(ApiResponse.success(syncRunService.execute("NPS_CSV", "FILE_IMPORT",
                () -> npsImportService.importCsv(filePath, referenceYyyymm),
                r -> new SyncRunService.RunCounts(r.total(), r.inserted(), r.failed(),
                        "skipped=" + r.skipped()))));
    }

    @PostMapping("/api-sync")
    @Operation(summary = "Sync NPS workplaces from odcloud OpenAPI (latest monthly snapshot)")
    public ResponseEntity<ApiResponse<NpsImportService.ImportResult>> syncApi(
            @RequestParam(name = "maxRows", required = false, defaultValue = "1000") int maxRows) {
        return ResponseEntity.ok(ApiResponse.success(syncRunService.execute("NPS_OPENAPI", "API_SYNC",
                () -> npsImportService.importApi(maxRows),
                r -> new SyncRunService.RunCounts(r.total(), r.inserted(), r.failed(),
                        "skipped=" + r.skipped()))));
    }

    @PostMapping("/history-sync")
    @Operation(summary = "Sync NPS monthly history for companies (per-company business number filter)")
    public ResponseEntity<ApiResponse<NpsImportService.ImportResult>> syncHistory(
            @RequestParam(name = "months", required = false, defaultValue = "12") int months,
            @RequestParam(name = "limit", required = false, defaultValue = "100") int limit) {
        return ResponseEntity.ok(ApiResponse.success(syncRunService.execute("NPS_OPENAPI", "HISTORY_SYNC",
                () -> npsImportService.importHistory(months, limit),
                r -> new SyncRunService.RunCounts(r.total(), r.inserted(), r.failed(),
                        "months=" + months + ", limit=" + limit + ", skipped=" + r.skipped()))));
    }
}

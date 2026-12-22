package com.shplatform.companyinsight.api.admin;

import com.shplatform.common.dto.ApiResponse;
import com.shplatform.companyinsight.domain.sync.SyncBatchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/sync")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin-Sync", description = "Batch sync status and execution admin API")
public class SyncBatchAdminController {

    private final SyncBatchService syncBatchService;

    public SyncBatchAdminController(SyncBatchService syncBatchService) {
        this.syncBatchService = syncBatchService;
    }

    @GetMapping("/batch")
    @Operation(summary = "Get batch sync progress")
    public ResponseEntity<ApiResponse<SyncBatchService.BatchStatus>> status() {
        return ResponseEntity.ok(ApiResponse.success(syncBatchService.status()));
    }

    @PostMapping("/batch")
    @Operation(summary = "Start batch sync for all sources")
    public ResponseEntity<ApiResponse<SyncBatchService.BatchStatus>> start() {
        try {
            return ResponseEntity.accepted().body(ApiResponse.success(syncBatchService.start()));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("BATCH_RUNNING", ex.getMessage()));
        }
    }

    @PostMapping("/batch/profile-backfill")
    @Operation(summary = "Start profile backfill for OpenDART, FSC, NTS, insurance and finance")
    public ResponseEntity<ApiResponse<SyncBatchService.BatchStatus>> startProfileBackfill() {
        try {
            return ResponseEntity.accepted().body(ApiResponse.success(syncBatchService.startProfileBackfill()));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("BATCH_RUNNING", ex.getMessage()));
        }
    }

    @PostMapping("/batch/full-refresh")
    @Operation(summary = "Start full NPS snapshot import and geocoding refresh")
    public ResponseEntity<ApiResponse<SyncBatchService.BatchStatus>> startFullRefresh() {
        try {
            return ResponseEntity.accepted().body(ApiResponse.success(syncBatchService.startFullRefresh()));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("BATCH_RUNNING", ex.getMessage()));
        }
    }
}

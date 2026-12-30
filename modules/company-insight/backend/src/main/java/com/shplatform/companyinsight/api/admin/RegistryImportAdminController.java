package com.shplatform.companyinsight.api.admin;

import com.shplatform.common.dto.ApiResponse;
import com.shplatform.companyinsight.domain.registry.RegistryImportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/registry/import")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin-Registry", description = "Business registry file import admin API")
public class RegistryImportAdminController {

    private final RegistryImportService registryImportService;

    public RegistryImportAdminController(RegistryImportService registryImportService) {
        this.registryImportService = registryImportService;
    }

    @PostMapping("/files")
    @Operation(summary = "Start async registry file import (KCOMWEL_FILE or SBIZ_FILE)")
    public ResponseEntity<ApiResponse<RegistryImportService.ImportStatus>> start(
            @RequestParam(name = "sourceSystem") String sourceSystem,
            @RequestParam(name = "filePath", required = false,
                    defaultValue = "/home/ubuntu/sh-platform/filesamples") String filePath) {
        try {
            return ResponseEntity.accepted().body(ApiResponse.success(registryImportService.start(sourceSystem, filePath)));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("IMPORT_RUNNING", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("INVALID_IMPORT_REQUEST", ex.getMessage()));
        }
    }

    @GetMapping("/status")
    @Operation(summary = "Get registry file import status")
    public ResponseEntity<ApiResponse<RegistryImportService.ImportStatus>> status() {
        return ResponseEntity.ok(ApiResponse.success(registryImportService.status()));
    }
}

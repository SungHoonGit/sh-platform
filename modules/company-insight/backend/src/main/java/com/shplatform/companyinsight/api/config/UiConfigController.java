package com.shplatform.companyinsight.api.config;

import com.shplatform.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/config")
@Tag(name = "Config", description = "Public UI configuration API")
public class UiConfigController {

    private final String naverMapClientId;

    public UiConfigController(@Value("${naver.map.client-id:}") String naverMapClientId) {
        this.naverMapClientId = naverMapClientId;
    }

    @GetMapping("/ui")
    @Operation(summary = "Public UI config (Naver Maps client id)")
    public ResponseEntity<ApiResponse<UiConfigResponse>> getUiConfig() {
        return ResponseEntity.ok(ApiResponse.success(new UiConfigResponse(naverMapClientId)));
    }

    record UiConfigResponse(String naverMapClientId) {}
}

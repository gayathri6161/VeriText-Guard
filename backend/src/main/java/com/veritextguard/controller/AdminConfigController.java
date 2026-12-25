package com.veritextguard.controller;

import com.veritextguard.config.RuntimeConfigService;
import com.veritextguard.dto.AdminConfigResponse;
import com.veritextguard.dto.UpdateAdminConfigRequest;
import com.veritextguard.security.VeriTextUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/config")
@PreAuthorize("hasRole('ADMIN')")
public class AdminConfigController {

    private final RuntimeConfigService runtimeConfigService;

    public AdminConfigController(RuntimeConfigService runtimeConfigService) {
        this.runtimeConfigService = runtimeConfigService;
    }

    @GetMapping
    public ResponseEntity<AdminConfigResponse> getConfig() {
        return ResponseEntity.ok(runtimeConfigService.getConfigResponse());
    }

    @PutMapping
    public ResponseEntity<AdminConfigResponse> updateConfig(
            @AuthenticationPrincipal VeriTextUserPrincipal adminUser,
            @Valid @RequestBody UpdateAdminConfigRequest requestDto,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(runtimeConfigService.updateConfig(requestDto, adminUser, request));
    }
}

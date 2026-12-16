package com.veritextguard.controller;

import com.veritextguard.dto.PagedResponse;
import com.veritextguard.dto.UpdateUserRoleRequest;
import com.veritextguard.dto.UpdateUserStatusRequest;
import com.veritextguard.dto.UserProfileResponse;
import com.veritextguard.security.VeriTextUserPrincipal;
import com.veritextguard.service.AdminUserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<UserProfileResponse>> listUsers(
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(adminUserService.listUsers(role, status, search, page, size));
    }

    @PatchMapping("/{userId}/status")
    public ResponseEntity<UserProfileResponse> updateStatus(
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateUserStatusRequest request,
            @AuthenticationPrincipal VeriTextUserPrincipal adminPrincipal,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(adminUserService.updateUserStatus(userId, request, adminPrincipal, httpRequest));
    }

    @PatchMapping("/{userId}/role")
    public ResponseEntity<UserProfileResponse> updateRole(
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateUserRoleRequest request,
            @AuthenticationPrincipal VeriTextUserPrincipal adminPrincipal,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(adminUserService.updateUserRole(userId, request, adminPrincipal, httpRequest));
    }
}

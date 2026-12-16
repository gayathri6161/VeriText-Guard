package com.veritextguard.service;

import com.veritextguard.dto.PagedResponse;
import com.veritextguard.dto.UpdateUserRoleRequest;
import com.veritextguard.dto.UpdateUserStatusRequest;
import com.veritextguard.dto.UserProfileResponse;
import com.veritextguard.entity.AccountStatus;
import com.veritextguard.entity.RoleEntity;
import com.veritextguard.entity.RoleName;
import com.veritextguard.entity.UserEntity;
import com.veritextguard.exception.ApiException;
import com.veritextguard.repository.RoleRepository;
import com.veritextguard.repository.UserRepository;
import com.veritextguard.security.VeriTextUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class AdminUserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final AuditService auditService;

    public AdminUserService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.auditService = auditService;
    }

    public PagedResponse<UserProfileResponse> listUsers(
            String roleParam,
            String statusParam,
            String search,
            int page,
            int size
    ) {
        RoleName roleFilter = parseOptionalRole(roleParam);
        AccountStatus statusFilter = parseOptionalStatus(statusParam);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);

        PagedResponse<UserEntity> users = userRepository.findUsers(roleFilter, statusFilter, search, safePage, safeSize);
        List<UserProfileResponse> mapped = users.content().stream()
                .map(AuthService::toProfileResponse)
                .toList();
        return new PagedResponse<>(mapped, users.page(), users.size(), users.totalElements(), users.totalPages());
    }

    @Transactional
    public UserProfileResponse updateUserStatus(
            UUID targetUserId,
            UpdateUserStatusRequest request,
            VeriTextUserPrincipal adminPrincipal,
            HttpServletRequest httpRequest
    ) {
        AccountStatus newStatus = parseRequiredStatus(request.accountStatus());
        UserEntity target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "ERR_USER_NOT_FOUND",
                        "User account not found."
                ));

        if (newStatus == AccountStatus.REJECTED && target.roleName() != RoleName.ROLE_FACULTY) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_INVALID_STATUS_TRANSITION",
                    "REJECTED status applies only to faculty accounts."
            );
        }

        if (target.roleName() == RoleName.ROLE_ADMIN
                && target.accountStatus() == AccountStatus.ACTIVE
                && newStatus != AccountStatus.ACTIVE
                && userRepository.countActiveAdmins() <= 1) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "ERR_LAST_ACTIVE_ADMIN",
                    "Cannot deactivate or disable the sole active administrator account."
            );
        }

        Instant now = Instant.now();
        userRepository.updateStatus(targetUserId, newStatus, now);

        String actionType = resolveStatusAuditAction(target, newStatus);
        String reasonNote = StringUtils.hasText(request.reason()) ? " (" + request.reason().trim() + ")" : "";
        auditService.recordEvent(
                adminPrincipal.getUserId(),
                adminPrincipal.getRoleName().name(),
                actionType,
                "User",
                targetUserId,
                "SUCCESS",
                httpRequest,
                "Status changed from " + target.accountStatus().name() + " to " + newStatus.name() + reasonNote
        );

        UserEntity updated = new UserEntity(
                target.userId(),
                target.email(),
                target.fullName(),
                target.passwordHash(),
                target.roleId(),
                target.roleName(),
                newStatus,
                target.createdAt(),
                now
        );
        return AuthService.toProfileResponse(updated);
    }

    @Transactional
    public UserProfileResponse updateUserRole(
            UUID targetUserId,
            UpdateUserRoleRequest request,
            VeriTextUserPrincipal adminPrincipal,
            HttpServletRequest httpRequest
    ) {
        RoleName newRoleName = parseRequiredRole(request.roleName());
        UserEntity target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "ERR_USER_NOT_FOUND",
                        "User account not found."
                ));

        if (target.roleName() == RoleName.ROLE_ADMIN
                && newRoleName != RoleName.ROLE_ADMIN
                && target.accountStatus() == AccountStatus.ACTIVE
                && userRepository.countActiveAdmins() <= 1) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "ERR_LAST_ACTIVE_ADMIN",
                    "Cannot demote the sole active administrator account."
            );
        }

        RoleEntity newRole = roleRepository.findByRoleName(newRoleName)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "ERR_ROLE_NOT_SEEDED",
                        "Target role is not initialized."
                ));

        Instant now = Instant.now();
        userRepository.updateRole(targetUserId, newRole.roleId(), now);

        auditService.recordEvent(
                adminPrincipal.getUserId(),
                adminPrincipal.getRoleName().name(),
                "ROLE_CHANGED",
                "User",
                targetUserId,
                "SUCCESS",
                httpRequest,
                "Role changed from " + target.roleName().name() + " to " + newRoleName.name()
        );

        UserEntity updated = new UserEntity(
                target.userId(),
                target.email(),
                target.fullName(),
                target.passwordHash(),
                newRole.roleId(),
                newRole.roleName(),
                target.accountStatus(),
                target.createdAt(),
                now
        );
        return AuthService.toProfileResponse(updated);
    }

    private String resolveStatusAuditAction(UserEntity target, AccountStatus newStatus) {
        if (target.roleName() == RoleName.ROLE_FACULTY && target.accountStatus() == AccountStatus.PENDING_APPROVAL) {
            if (newStatus == AccountStatus.ACTIVE) {
                return "FACULTY_APPROVED";
            }
            if (newStatus == AccountStatus.REJECTED) {
                return "FACULTY_REJECTED";
            }
        }
        return "USER_STATUS_CHANGED";
    }

    private RoleName parseOptionalRole(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        return parseRequiredRole(raw);
    }

    private RoleName parseRequiredRole(String raw) {
        try {
            return RoleName.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR_INVALID_ROLE", "Invalid role value.");
        }
    }

    private AccountStatus parseOptionalStatus(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        return parseRequiredStatus(raw);
    }

    private AccountStatus parseRequiredStatus(String raw) {
        try {
            return AccountStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR_INVALID_STATUS", "Invalid account status value.");
        }
    }
}

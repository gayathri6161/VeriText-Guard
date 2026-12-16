package com.veritextguard.entity;

import java.time.Instant;
import java.util.UUID;

public record UserEntity(
        UUID userId,
        String email,
        String fullName,
        String passwordHash,
        UUID roleId,
        RoleName roleName,
        AccountStatus accountStatus,
        Instant createdAt,
        Instant updatedAt
) {
}

package com.veritextguard.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Safe user profile projection; never exposes password hashes.
 */
public record UserProfileResponse(
        UUID userId,
        String email,
        String fullName,
        String roleName,
        String accountStatus,
        Instant createdAt
) {
}

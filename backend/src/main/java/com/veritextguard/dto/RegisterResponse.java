package com.veritextguard.dto;

import java.util.UUID;

public record RegisterResponse(
        UUID userId,
        String email,
        String fullName,
        String roleName,
        String accountStatus,
        String message
) {
}

package com.veritextguard.dto;

import java.util.UUID;

public record ReviewerOptionResponse(
        UUID userId,
        String fullName,
        String email
) {
}

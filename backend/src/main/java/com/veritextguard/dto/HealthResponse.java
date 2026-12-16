package com.veritextguard.dto;

import java.time.Instant;

/**
 * Health status response aligned with GET /api/v1/health API contract.
 */
public record HealthResponse(
        String status,
        String database,
        Instant timestamp
) {
}

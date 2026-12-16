package com.veritextguard.dto;

import java.time.Instant;
import java.util.Map;

/**
 * Standardized REST error envelope aligned with docs/design/api-contracts.md.
 */
public record ApiErrorResponse(
        String requestId,
        Instant timestamp,
        int status,
        String errorCode,
        String message,
        String path,
        Map<String, Object> details
) {
}

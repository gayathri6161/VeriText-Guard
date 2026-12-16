package com.veritextguard.dto;

import java.util.List;

/**
 * Standardized pagination response envelope aligned with docs/design/api-contracts.md.
 */
public record PagedResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}

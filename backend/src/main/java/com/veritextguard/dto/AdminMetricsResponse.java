package com.veritextguard.dto;

import java.util.Map;

public record AdminMetricsResponse(
        long totalUsers,
        long activeStudentsCount,
        long activeFacultyCount,
        long pendingFacultyApprovalsCount,
        long activeDocumentsCount,
        long totalCorpusEntriesCount,
        long enabledCorpusEntriesCount,
        Map<String, Long> jobsByStatus
) {
}

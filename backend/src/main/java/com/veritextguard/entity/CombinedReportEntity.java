package com.veritextguard.entity;

import java.time.Instant;
import java.util.UUID;

public record CombinedReportEntity(
        UUID reportId,
        UUID jobId,
        UUID plagiarismResultId,
        UUID aiResultId,
        ReportFormat reportFormat,
        String humanReviewNotice,
        String reportStorageKey,
        Instant generatedAt
) {
}

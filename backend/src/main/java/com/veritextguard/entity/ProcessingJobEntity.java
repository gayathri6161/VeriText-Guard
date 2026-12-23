package com.veritextguard.entity;

import java.time.Instant;
import java.util.UUID;

public record ProcessingJobEntity(
        UUID jobId,
        UUID documentId,
        UUID initiatedByUserId,
        JobStatus jobStatus,
        String failureCode,
        String failureMessage,
        Instant createdAt,
        Instant startedAt,
        Instant completedAt,
        Long durationMs
) {
}

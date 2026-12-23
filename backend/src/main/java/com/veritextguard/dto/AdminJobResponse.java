package com.veritextguard.dto;

import com.veritextguard.entity.JobStatus;

import java.time.Instant;
import java.util.UUID;

public record AdminJobResponse(
        UUID jobId,
        UUID documentId,
        UUID initiatedByUserId,
        JobStatus jobStatus,
        String failureCode,
        String failureMessage,
        String declaredExtension,
        long fileSizeBytes,
        Instant createdAt,
        Instant startedAt,
        Instant completedAt,
        Long durationMs
) {
}

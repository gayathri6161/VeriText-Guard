package com.veritextguard.dto;

import com.veritextguard.entity.JobStatus;

import java.time.Instant;
import java.util.UUID;

public record ProcessingJobResponse(
        UUID jobId,
        UUID documentId,
        JobStatus jobStatus,
        Instant createdAt,
        Instant startedAt,
        Instant completedAt,
        Long durationMs,
        String failureCode,
        String failureMessage,
        UUID reportId
) {
}

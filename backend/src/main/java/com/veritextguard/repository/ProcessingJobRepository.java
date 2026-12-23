package com.veritextguard.repository;

import com.veritextguard.dto.PagedResponse;
import com.veritextguard.entity.JobStatus;
import com.veritextguard.entity.ProcessingJobEntity;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProcessingJobRepository {

    ProcessingJobEntity save(ProcessingJobEntity job);

    Optional<ProcessingJobEntity> findById(UUID jobId);

    boolean existsActiveJobForDocument(UUID documentId);

    boolean claimPendingJob(UUID jobId, Instant startedAt);

    boolean markCompleted(UUID jobId, Instant completedAt, long durationMs);

    boolean markFailedFromActive(
            UUID jobId,
            String failureCode,
            String failureMessage,
            Instant completedAt,
            Long durationMs
    );

    boolean markStaleProcessingJobFailed(
            UUID jobId,
            Instant staleCutoff,
            Instant completedAt,
            String failureCode,
            String failureMessage
    );

    boolean markStalePendingJobFailed(
            UUID jobId,
            Instant staleCutoff,
            Instant completedAt,
            String failureCode,
            String failureMessage
    );

    List<ProcessingJobEntity> findInFlightJobs();

    PagedResponse<AdminJobProjection> findAllJobs(JobStatus statusFilter, int page, int size);

    record AdminJobProjection(
            UUID jobId,
            UUID documentId,
            UUID initiatedByUserId,
            JobStatus jobStatus,
            String failureCode,
            String failureMessage,
            Instant createdAt,
            Instant startedAt,
            Instant completedAt,
            Long durationMs,
            String declaredExtension,
            long fileSizeBytes
    ) {
    }
}

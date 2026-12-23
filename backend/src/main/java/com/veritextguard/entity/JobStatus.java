package com.veritextguard.entity;

/**
 * Async processing job status matching V001 chk_processing_jobs_status.
 */
public enum JobStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    FAILED
}

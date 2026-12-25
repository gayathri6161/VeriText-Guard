package com.veritextguard.config;

import com.veritextguard.entity.ExtractionStatus;
import com.veritextguard.entity.JobStatus;
import com.veritextguard.entity.ProcessingJobEntity;
import com.veritextguard.repository.ProcessingJobRepository;
import com.veritextguard.repository.TextExtractionRepository;
import com.veritextguard.repository.UploadedDocumentRepository;
import com.veritextguard.service.AnalysisWorkerService;
import com.veritextguard.service.AuditService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Recovers interrupted PROCESSING jobs and handles leftover PENDING jobs deterministically
 * on startup (@Order(3)), and enforces runtime stale-job timeouts periodically without
 * interfering with recently claimed or completed jobs.
 */
@Component
@Order(3)
public class ProcessingJobRecoveryRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ProcessingJobRecoveryRunner.class);

    private final ProcessingJobRepository processingJobRepository;
    private final UploadedDocumentRepository uploadedDocumentRepository;
    private final TextExtractionRepository textExtractionRepository;
    private final AnalysisWorkerService analysisWorkerService;
    private final RuntimeConfigService runtimeConfigService;
    private final AuditService auditService;

    public ProcessingJobRecoveryRunner(
            ProcessingJobRepository processingJobRepository,
            UploadedDocumentRepository uploadedDocumentRepository,
            TextExtractionRepository textExtractionRepository,
            AnalysisWorkerService analysisWorkerService,
            AnalysisProperties analysisProperties,
            AuditService auditService
    ) {
        this(
                processingJobRepository,
                uploadedDocumentRepository,
                textExtractionRepository,
                analysisWorkerService,
                RuntimeConfigService.fromProperties(
                        new UploadProperties(10_485_760L, 255, 180),
                        analysisProperties,
                        new StorageProperties(null, 60, 60, 3_600_000L)
                ),
                auditService
        );
    }

    @Autowired
    public ProcessingJobRecoveryRunner(
            ProcessingJobRepository processingJobRepository,
            UploadedDocumentRepository uploadedDocumentRepository,
            TextExtractionRepository textExtractionRepository,
            AnalysisWorkerService analysisWorkerService,
            RuntimeConfigService runtimeConfigService,
            AuditService auditService
    ) {
        this.processingJobRepository = processingJobRepository;
        this.uploadedDocumentRepository = uploadedDocumentRepository;
        this.textExtractionRepository = textExtractionRepository;
        this.analysisWorkerService = analysisWorkerService;
        this.runtimeConfigService = runtimeConfigService;
        this.auditService = auditService;
    }

    @Override
    public void run(ApplicationArguments args) {
        recoverInFlightJobs();
    }

    public RecoverySummary recoverInFlightJobs() {
        int failedInterrupted = 0;
        int failedStaleOrDeleted = 0;
        int requeuedPending = 0;

        try {
            List<ProcessingJobEntity> inFlight = processingJobRepository.findInFlightJobs();
            Instant now = Instant.now();
            Instant staleCutoff = now.minus(
                    Duration.ofMinutes(runtimeConfigService.getSnapshot().staleJobTimeoutMinutes())
            );

            for (ProcessingJobEntity job : inFlight) {
                if (job.jobStatus() == JobStatus.PROCESSING) {
                    Instant startRef = job.startedAt() != null ? job.startedAt() : job.createdAt();
                    long durationMs = Math.max(0L, Duration.between(startRef, now).toMillis());
                    if (processingJobRepository.markFailedFromActive(
                            job.jobId(),
                            "ERR_SERVER_RESTART_INTERRUPTED",
                            "Analysis was interrupted by a server restart before completion. Please re-run analysis.",
                            now,
                            durationMs
                    )) {
                        failedInterrupted++;
                        auditService.recordEvent(
                                job.initiatedByUserId(),
                                "ANONYMOUS",
                                "ANALYSIS_RECOVERED_FAILED",
                                "ProcessingJob",
                                job.jobId(),
                                "FAILURE",
                                null,
                                "Marked interrupted PROCESSING job FAILED during startup recovery"
                        );
                    }
                    continue;
                }

                if (job.jobStatus() == JobStatus.PENDING) {
                    boolean activeDocExists = uploadedDocumentRepository.findActiveById(job.documentId()).isPresent();
                    boolean extractionReady = activeDocExists && textExtractionRepository
                            .findByDocumentId(job.documentId())
                            .map(r -> r.extractionStatus() == ExtractionStatus.SUCCESS && r.extractedText() != null)
                            .orElse(false);

                    if (!activeDocExists || !extractionReady) {
                        if (processingJobRepository.markFailedFromActive(
                                job.jobId(),
                                "ERR_DOCUMENT_DELETED",
                                "Pending analysis could not resume because the document was deleted or unavailable.",
                                now,
                                0L
                        )) {
                            failedStaleOrDeleted++;
                        }
                    } else if (job.createdAt().isBefore(staleCutoff)) {
                        long durationMs = Math.max(0L, Duration.between(job.createdAt(), now).toMillis());
                        if (processingJobRepository.markFailedFromActive(
                                job.jobId(),
                                "ERR_STALE_JOB_EXPIRED",
                                "Pending analysis job expired before processing could begin. Please re-run analysis.",
                                now,
                                durationMs
                        )) {
                            failedStaleOrDeleted++;
                        }
                    } else {
                        analysisWorkerService.processJobAsync(job.jobId());
                        requeuedPending++;
                    }
                }
            }

            if (failedInterrupted + failedStaleOrDeleted + requeuedPending > 0) {
                log.info("Processing job startup recovery: interruptedFailed={}, staleOrDeletedFailed={}, pendingRequeued={}",
                        failedInterrupted, failedStaleOrDeleted, requeuedPending);
            }
        } catch (DataAccessException ex) {
            log.debug("Skipping job startup recovery because database is unavailable.");
        }

        return new RecoverySummary(failedInterrupted, failedStaleOrDeleted, requeuedPending);
    }

    @Scheduled(fixedDelayString = "${app.analysis.stale-recovery-interval-ms:300000}")
    public RecoverySummary recoverStaleJobsPeriodically() {
        int failedStaleProcessing = 0;
        int failedStaleOrDeletedPending = 0;

        try {
            List<ProcessingJobEntity> inFlight = processingJobRepository.findInFlightJobs();
            Instant now = Instant.now();
            Instant staleCutoff = now.minus(
                    Duration.ofMinutes(runtimeConfigService.getSnapshot().staleJobTimeoutMinutes())
            );

            for (ProcessingJobEntity job : inFlight) {
                if (job.jobStatus() == JobStatus.PROCESSING) {
                    if (processingJobRepository.markStaleProcessingJobFailed(
                            job.jobId(),
                            staleCutoff,
                            now,
                            "ERR_STALE_JOB_EXPIRED",
                            "Analysis job exceeded the configured execution timeout. Please re-run analysis."
                    )) {
                        failedStaleProcessing++;
                        auditService.recordEvent(
                                job.initiatedByUserId(),
                                "ANONYMOUS",
                                "ANALYSIS_STALE_TIMEOUT",
                                "ProcessingJob",
                                job.jobId(),
                                "FAILURE",
                                null,
                                "Marked stale PROCESSING job FAILED after exceeding timeout"
                        );
                    }
                    continue;
                }

                if (job.jobStatus() == JobStatus.PENDING) {
                    boolean activeDocExists = uploadedDocumentRepository.findActiveById(job.documentId()).isPresent();
                    boolean extractionReady = activeDocExists && textExtractionRepository
                            .findByDocumentId(job.documentId())
                            .map(r -> r.extractionStatus() == ExtractionStatus.SUCCESS && r.extractedText() != null)
                            .orElse(false);

                    if (!activeDocExists || !extractionReady) {
                        if (processingJobRepository.markStalePendingJobFailed(
                                job.jobId(),
                                now.plusSeconds(1),
                                now,
                                "ERR_DOCUMENT_DELETED",
                                "Pending analysis could not proceed because the document was deleted or unavailable."
                        )) {
                            failedStaleOrDeletedPending++;
                        }
                    } else if (processingJobRepository.markStalePendingJobFailed(
                            job.jobId(),
                            staleCutoff,
                            now,
                            "ERR_STALE_JOB_EXPIRED",
                            "Pending analysis job exceeded the queue timeout before processing began. Please re-run analysis."
                    )) {
                        failedStaleOrDeletedPending++;
                        auditService.recordEvent(
                                job.initiatedByUserId(),
                                "ANONYMOUS",
                                "ANALYSIS_STALE_TIMEOUT",
                                "ProcessingJob",
                                job.jobId(),
                                "FAILURE",
                                null,
                                "Marked stale PENDING job FAILED after exceeding timeout"
                        );
                    }
                }
            }

            if (failedStaleProcessing + failedStaleOrDeletedPending > 0) {
                log.info("Runtime stale-job recovery: staleProcessingFailed={}, staleOrDeletedPendingFailed={}",
                        failedStaleProcessing, failedStaleOrDeletedPending);
            }
        } catch (DataAccessException ex) {
            log.debug("Skipping runtime stale-job recovery because database is unavailable.");
        }

        return new RecoverySummary(failedStaleProcessing, failedStaleOrDeletedPending, 0);
    }

    public record RecoverySummary(int failedInterrupted, int failedStaleOrDeleted, int requeuedPending) {
    }
}

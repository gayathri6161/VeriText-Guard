package com.veritextguard.service;

import com.veritextguard.dto.ProcessingJobResponse;
import com.veritextguard.entity.ExtractionStatus;
import com.veritextguard.entity.JobStatus;
import com.veritextguard.entity.ProcessingJobEntity;
import com.veritextguard.entity.RoleName;
import com.veritextguard.entity.TextExtractionRecordEntity;
import com.veritextguard.entity.UploadedDocumentEntity;
import com.veritextguard.exception.ApiException;
import com.veritextguard.repository.DatasetProvenanceRepository;
import com.veritextguard.repository.ProcessingJobRepository;
import com.veritextguard.repository.TextExtractionRepository;
import com.veritextguard.repository.UploadedDocumentRepository;
import com.veritextguard.security.VeriTextUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.UUID;

/**
 * Validates access/preconditions and enqueues Spring Boot asynchronous analysis jobs (ASM-08).
 */
@Service
public class AnalysisOrchestrationService {

    private final UploadedDocumentRepository uploadedDocumentRepository;
    private final TextExtractionRepository textExtractionRepository;
    private final ProcessingJobRepository processingJobRepository;
    private final DatasetProvenanceRepository corpusRepository;
    private final DocumentAccessPolicy documentAccessPolicy;
    private final AnalysisWorkerService analysisWorkerService;
    private final AuditService auditService;
    private final TransactionTemplate transactionTemplate;

    public AnalysisOrchestrationService(
            UploadedDocumentRepository uploadedDocumentRepository,
            TextExtractionRepository textExtractionRepository,
            ProcessingJobRepository processingJobRepository,
            DatasetProvenanceRepository corpusRepository,
            DocumentAccessPolicy documentAccessPolicy,
            AnalysisWorkerService analysisWorkerService,
            AuditService auditService,
            PlatformTransactionManager transactionManager
    ) {
        this.uploadedDocumentRepository = uploadedDocumentRepository;
        this.textExtractionRepository = textExtractionRepository;
        this.processingJobRepository = processingJobRepository;
        this.corpusRepository = corpusRepository;
        this.documentAccessPolicy = documentAccessPolicy;
        this.analysisWorkerService = analysisWorkerService;
        this.auditService = auditService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public ProcessingJobResponse initiateAnalysis(
            VeriTextUserPrincipal currentUser,
            UUID documentId,
            HttpServletRequest request
    ) {
        if (currentUser.getRoleName() == RoleName.ROLE_ADMIN) {
            auditService.recordEvent(
                    currentUser.getUserId(),
                    currentUser.getRoleName().name(),
                    "ANALYSIS_START_DENIED",
                    "UploadedDocument",
                    documentId,
                    "DENIED",
                    request,
                    "Administrators cannot initiate content analysis"
            );
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ERR_ACCESS_DENIED",
                    "Administrators cannot initiate document analysis."
            );
        }

        UploadedDocumentEntity doc = uploadedDocumentRepository.findActiveById(documentId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "ERR_DOCUMENT_NOT_FOUND",
                        "Document not found."
                ));

        if (!documentAccessPolicy.canAccessDocumentContent(
                currentUser.getUserId(),
                currentUser.getRoleName(),
                doc.ownerUserId(),
                doc.authorizedReviewerId()
        )) {
            auditService.recordEvent(
                    currentUser.getUserId(),
                    currentUser.getRoleName().name(),
                    "ANALYSIS_START_DENIED",
                    "UploadedDocument",
                    documentId,
                    "DENIED",
                    request,
                    "Unauthorized attempt to initiate document analysis"
            );
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ERR_ACCESS_DENIED",
                    "You do not have permission to analyze this document."
            );
        }

        TextExtractionRecordEntity extraction = textExtractionRepository.findByDocumentId(documentId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "ERR_EXTRACTION_NOT_READY",
                        "Document has no valid extracted text available for analysis."
                ));
        if (extraction.extractionStatus() != ExtractionStatus.SUCCESS || extraction.extractedText() == null) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_EXTRACTION_NOT_READY",
                    "Document text extraction did not succeed and cannot be analyzed."
            );
        }

        if (processingJobRepository.existsActiveJobForDocument(documentId)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "ERR_ANALYSIS_ALREADY_IN_PROGRESS",
                    "An analysis job for this document is already pending or running."
            );
        }

        if (corpusRepository.countEnabled() <= 0) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_CORPUS_UNAVAILABLE",
                    "Plagiarism analysis cannot be started because no enabled reference corpus entries exist."
            );
        }

        UUID jobId = UUID.randomUUID();
        Instant now = Instant.now();

        ProcessingJobEntity savedJob = transactionTemplate.execute(status -> {
            ProcessingJobEntity job = new ProcessingJobEntity(
                    jobId,
                    documentId,
                    currentUser.getUserId(),
                    JobStatus.PENDING,
                    null,
                    null,
                    now,
                    null,
                    null,
                    null
            );
            processingJobRepository.save(job);
            auditService.recordEvent(
                    currentUser.getUserId(),
                    currentUser.getRoleName().name(),
                    "ANALYSIS_STARTED",
                    "ProcessingJob",
                    jobId,
                    "SUCCESS",
                    request,
                    "Queued async analysis job for document " + documentId
            );

            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        analysisWorkerService.processJobAsync(jobId);
                    }
                });
            }
            return job;
        });

        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            analysisWorkerService.processJobAsync(jobId);
        }

        return new ProcessingJobResponse(
                savedJob.jobId(),
                savedJob.documentId(),
                savedJob.jobStatus(),
                savedJob.createdAt(),
                savedJob.startedAt(),
                savedJob.completedAt(),
                savedJob.durationMs(),
                savedJob.failureCode(),
                savedJob.failureMessage(),
                null
        );
    }
}

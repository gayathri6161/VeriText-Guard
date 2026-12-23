package com.veritextguard.service;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import com.veritextguard.entity.AiAssessmentResultEntity;
import com.veritextguard.entity.CombinedReportEntity;
import com.veritextguard.entity.DatasetProvenanceEntity;
import com.veritextguard.entity.ExtractionStatus;
import com.veritextguard.entity.PlagiarismMatchEntity;
import com.veritextguard.entity.PlagiarismResultEntity;
import com.veritextguard.entity.ProcessingJobEntity;
import com.veritextguard.entity.ReportFormat;
import com.veritextguard.entity.TextExtractionRecordEntity;
import com.veritextguard.entity.UploadedDocumentEntity;
import com.veritextguard.exception.ApiException;
import com.veritextguard.repository.AiAssessmentResultRepository;
import com.veritextguard.repository.CombinedReportRepository;
import com.veritextguard.repository.DatasetProvenanceRepository;
import com.veritextguard.repository.PlagiarismResultRepository;
import com.veritextguard.repository.ProcessingJobRepository;
import com.veritextguard.repository.TextExtractionRepository;
import com.veritextguard.repository.UploadedDocumentRepository;
import com.veritextguard.service.detection.AiAssessmentEngine;
import com.veritextguard.service.detection.PlagiarismDetectionEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Asynchronous processing worker executing corpus-bounded plagiarism analysis,
 * stylometric AI assessment, and atomic result/report persistence.
 */
@Service
public class AnalysisWorkerService {

    public static final String MANDATORY_HUMAN_REVIEW_NOTICE =
            "VeriText Guard outputs are decision-support signals only. They do NOT constitute definitive proof "
                    + "of plagiarism or AI authorship. Human review is mandatory before any consequential academic decision.";

    private static final Logger log = LoggerFactory.getLogger(AnalysisWorkerService.class);

    private final ProcessingJobRepository processingJobRepository;
    private final UploadedDocumentRepository uploadedDocumentRepository;
    private final TextExtractionRepository textExtractionRepository;
    private final DatasetProvenanceRepository corpusRepository;
    private final PlagiarismResultRepository plagiarismResultRepository;
    private final AiAssessmentResultRepository aiAssessmentResultRepository;
    private final CombinedReportRepository combinedReportRepository;
    private final PlagiarismDetectionEngine plagiarismEngine;
    private final AiAssessmentEngine aiAssessmentEngine;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate writeTransactionTemplate;
    private final TransactionTemplate failureTransactionTemplate;

    public AnalysisWorkerService(
            ProcessingJobRepository processingJobRepository,
            UploadedDocumentRepository uploadedDocumentRepository,
            TextExtractionRepository textExtractionRepository,
            DatasetProvenanceRepository corpusRepository,
            PlagiarismResultRepository plagiarismResultRepository,
            AiAssessmentResultRepository aiAssessmentResultRepository,
            CombinedReportRepository combinedReportRepository,
            PlagiarismDetectionEngine plagiarismEngine,
            AiAssessmentEngine aiAssessmentEngine,
            AuditService auditService,
            ObjectMapper objectMapper,
            PlatformTransactionManager transactionManager
    ) {
        this.processingJobRepository = processingJobRepository;
        this.uploadedDocumentRepository = uploadedDocumentRepository;
        this.textExtractionRepository = textExtractionRepository;
        this.corpusRepository = corpusRepository;
        this.plagiarismResultRepository = plagiarismResultRepository;
        this.aiAssessmentResultRepository = aiAssessmentResultRepository;
        this.combinedReportRepository = combinedReportRepository;
        this.plagiarismEngine = plagiarismEngine;
        this.aiAssessmentEngine = aiAssessmentEngine;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.writeTransactionTemplate = new TransactionTemplate(transactionManager);
        this.failureTransactionTemplate = new TransactionTemplate(transactionManager);
        this.failureTransactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Async("analysisTaskExecutor")
    public void processJobAsync(UUID jobId) {
        processJob(jobId);
    }

    public void processJob(UUID jobId) {
        Instant startedAt = Instant.now();
        boolean claimed = processingJobRepository.claimPendingJob(jobId, startedAt);
        if (!claimed) {
            log.debug("Skipping jobId={} because it is no longer PENDING or was claimed by another worker.", jobId);
            return;
        }

        try {
            ProcessingJobEntity job = processingJobRepository.findById(jobId)
                    .orElseThrow(() -> new IllegalStateException("Claimed processing job not found: " + jobId));

            UploadedDocumentEntity doc = uploadedDocumentRepository.findActiveById(job.documentId())
                    .orElseThrow(() -> new ApiException(
                            org.springframework.http.HttpStatus.NOT_FOUND,
                            "ERR_DOCUMENT_DELETED",
                            "Document was deleted before analysis could complete."
                    ));

            TextExtractionRecordEntity extraction = textExtractionRepository.findByDocumentId(doc.documentId())
                    .filter(r -> r.extractionStatus() == ExtractionStatus.SUCCESS && r.extractedText() != null)
                    .orElseThrow(() -> new ApiException(
                            org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY,
                            "ERR_EXTRACTION_NOT_READY",
                            "Document has no valid extracted text available."
                    ));

            List<DatasetProvenanceEntity> enabledCorpus = corpusRepository.findAllEnabled();
            if (enabledCorpus.isEmpty()) {
                throw new ApiException(
                        org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY,
                        "ERR_CORPUS_UNAVAILABLE",
                        "Analysis aborted because no enabled reference corpus documents are currently available."
                );
            }

            PlagiarismDetectionEngine.PlagiarismComputation plagiarism =
                    plagiarismEngine.analyze(extraction.extractedText(), enabledCorpus);
            AiAssessmentEngine.AiAssessmentComputation aiResult =
                    aiAssessmentEngine.assess(extraction.extractedText());

            persistResultsAtomically(job, startedAt, plagiarism, aiResult);
        } catch (ApiException ex) {
            recordJobFailure(jobId, startedAt, ex.getErrorCode(), ex.getMessage());
        } catch (Exception ex) {
            log.error("Unexpected failure while processing jobId={}", jobId, ex);
            recordJobFailure(
                    jobId,
                    startedAt,
                    "ERR_ANALYSIS_PROCESSING_FAILED",
                    "Document analysis failed unexpectedly due to an internal processing error."
            );
        }
    }

    private void persistResultsAtomically(
            ProcessingJobEntity job,
            Instant startedAt,
            PlagiarismDetectionEngine.PlagiarismComputation plagiarism,
            AiAssessmentEngine.AiAssessmentComputation aiResult
    ) {
        String signalBreakdownJson;
        try {
            signalBreakdownJson = objectMapper.writeValueAsString(aiResult.signalBreakdown());
        } catch (JacksonException ex) {
            throw new IllegalStateException("Unable to serialize AI signal breakdown", ex);
        }

        writeTransactionTemplate.executeWithoutResult(status -> {
            Instant completedAt = Instant.now();
            long durationMs = Math.max(0L, Duration.between(startedAt, completedAt).toMillis());

            UUID plagiarismResultId = UUID.randomUUID();
            PlagiarismResultEntity plagiarismEntity = new PlagiarismResultEntity(
                    plagiarismResultId,
                    job.jobId(),
                    plagiarism.overallSimilarityPct(),
                    plagiarism.similarityBand(),
                    plagiarism.corpusDocCount(),
                    plagiarism.corpusScopeNotice(),
                    plagiarism.algorithmVersion(),
                    completedAt
            );
            plagiarismResultRepository.saveResult(plagiarismEntity);

            List<PlagiarismMatchEntity> matchEntities = plagiarism.matches().stream()
                    .map(m -> new PlagiarismMatchEntity(
                            UUID.randomUUID(),
                            plagiarismResultId,
                            m.corpusEntryId(),
                            m.matchSimilarityPct(),
                            m.submittedStartOffset(),
                            m.submittedEndOffset(),
                            m.matchedExcerpt()
                    ))
                    .toList();
            plagiarismResultRepository.saveMatches(matchEntities);

            UUID aiResultId = UUID.randomUUID();
            AiAssessmentResultEntity aiEntity = new AiAssessmentResultEntity(
                    aiResultId,
                    job.jobId(),
                    aiResult.aiLikelihoodScore(),
                    aiResult.likelihoodBand(),
                    signalBreakdownJson,
                    aiResult.probabilisticDisclaimer(),
                    aiResult.modelVersion(),
                    completedAt
            );
            aiAssessmentResultRepository.save(aiEntity);

            UUID reportId = UUID.randomUUID();
            CombinedReportEntity reportEntity = new CombinedReportEntity(
                    reportId,
                    job.jobId(),
                    plagiarismResultId,
                    aiResultId,
                    ReportFormat.JSON,
                    MANDATORY_HUMAN_REVIEW_NOTICE,
                    null,
                    completedAt
            );
            combinedReportRepository.save(reportEntity);

            boolean completed = processingJobRepository.markCompleted(job.jobId(), completedAt, durationMs);
            if (!completed) {
                throw new IllegalStateException("Job was no longer in PROCESSING state at completion: " + job.jobId());
            }

            auditService.recordEvent(
                    job.initiatedByUserId(),
                    "ANONYMOUS",
                    "ANALYSIS_COMPLETED",
                    "ProcessingJob",
                    job.jobId(),
                    "SUCCESS",
                    null,
                    "Completed analysis job in " + durationMs + " ms (reportId=" + reportId + ")"
            );
        });
    }

    private void recordJobFailure(UUID jobId, Instant startedAt, String failureCode, String failureMessage) {
        failureTransactionTemplate.executeWithoutResult(status -> {
            Instant completedAt = Instant.now();
            long durationMs = Math.max(0L, Duration.between(startedAt, completedAt).toMillis());
            processingJobRepository.markFailedFromActive(jobId, failureCode, failureMessage, completedAt, durationMs);

            UUID initiator = processingJobRepository.findById(jobId)
                    .map(ProcessingJobEntity::initiatedByUserId)
                    .orElse(null);

            auditService.recordEvent(
                    initiator,
                    "ANONYMOUS",
                    "ANALYSIS_FAILED",
                    "ProcessingJob",
                    jobId,
                    "FAILURE",
                    null,
                    "Analysis failed with code=" + failureCode
            );
        });
    }
}

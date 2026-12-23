package com.veritextguard.service;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.veritextguard.dto.AdminJobResponse;
import com.veritextguard.dto.AiAssessmentResultResponse;
import com.veritextguard.dto.CombinedReportResponse;
import com.veritextguard.dto.PagedResponse;
import com.veritextguard.dto.PlagiarismMatchResponse;
import com.veritextguard.dto.PlagiarismResultResponse;
import com.veritextguard.dto.ProcessingJobResponse;
import com.veritextguard.entity.AiAssessmentResultEntity;
import com.veritextguard.entity.CombinedReportEntity;
import com.veritextguard.entity.JobStatus;
import com.veritextguard.entity.PlagiarismResultEntity;
import com.veritextguard.entity.ProcessingJobEntity;
import com.veritextguard.repository.AiAssessmentResultRepository;
import com.veritextguard.repository.CombinedReportRepository;
import com.veritextguard.repository.PlagiarismResultRepository;
import com.veritextguard.repository.ProcessingJobRepository;
import com.veritextguard.repository.UploadedDocumentRepository;
import com.veritextguard.exception.ApiException;
import com.veritextguard.security.VeriTextUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Enforces document ownership / shared-reviewer authorization across job status,
 * plagiarism result, AI assessment result, and combined report retrieval (IDOR defense).
 */
@Service
public class ReportQueryService {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final ProcessingJobRepository processingJobRepository;
    private final UploadedDocumentRepository uploadedDocumentRepository;
    private final PlagiarismResultRepository plagiarismResultRepository;
    private final AiAssessmentResultRepository aiAssessmentResultRepository;
    private final CombinedReportRepository combinedReportRepository;
    private final DocumentAccessPolicy documentAccessPolicy;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public ReportQueryService(
            ProcessingJobRepository processingJobRepository,
            UploadedDocumentRepository uploadedDocumentRepository,
            PlagiarismResultRepository plagiarismResultRepository,
            AiAssessmentResultRepository aiAssessmentResultRepository,
            CombinedReportRepository combinedReportRepository,
            DocumentAccessPolicy documentAccessPolicy,
            AuditService auditService,
            ObjectMapper objectMapper
    ) {
        this.processingJobRepository = processingJobRepository;
        this.uploadedDocumentRepository = uploadedDocumentRepository;
        this.plagiarismResultRepository = plagiarismResultRepository;
        this.aiAssessmentResultRepository = aiAssessmentResultRepository;
        this.combinedReportRepository = combinedReportRepository;
        this.documentAccessPolicy = documentAccessPolicy;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    public ProcessingJobResponse getJobStatus(
            VeriTextUserPrincipal currentUser,
            UUID jobId,
            HttpServletRequest request
    ) {
        AuthorizedJobContext ctx = loadAuthorizedJob(currentUser, jobId, request, "JOB_READ_DENIED");
        UUID reportId = ctx.job().jobStatus() == JobStatus.COMPLETED
                ? combinedReportRepository.findByJobId(jobId).map(CombinedReportEntity::reportId).orElse(null)
                : null;

        return new ProcessingJobResponse(
                ctx.job().jobId(),
                ctx.job().documentId(),
                ctx.job().jobStatus(),
                ctx.job().createdAt(),
                ctx.job().startedAt(),
                ctx.job().completedAt(),
                ctx.job().durationMs(),
                ctx.job().failureCode(),
                ctx.job().failureMessage(),
                reportId
        );
    }

    public PlagiarismResultResponse getPlagiarismResultByJobId(
            VeriTextUserPrincipal currentUser,
            UUID jobId,
            HttpServletRequest request
    ) {
        AuthorizedJobContext ctx = loadAuthorizedJob(currentUser, jobId, request, "PLAGIARISM_RESULT_READ_DENIED");
        requireCompleted(ctx.job());
        return loadPlagiarismResponse(jobId);
    }

    public AiAssessmentResultResponse getAiResultByJobId(
            VeriTextUserPrincipal currentUser,
            UUID jobId,
            HttpServletRequest request
    ) {
        AuthorizedJobContext ctx = loadAuthorizedJob(currentUser, jobId, request, "AI_RESULT_READ_DENIED");
        requireCompleted(ctx.job());
        return loadAiResponse(jobId);
    }

    public CombinedReportResponse getCombinedReportByJobId(
            VeriTextUserPrincipal currentUser,
            UUID jobId,
            HttpServletRequest request
    ) {
        AuthorizedJobContext ctx = loadAuthorizedJob(currentUser, jobId, request, "REPORT_READ_DENIED");
        requireCompleted(ctx.job());
        CombinedReportEntity report = combinedReportRepository.findByJobId(jobId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "ERR_REPORT_NOT_FOUND",
                        "Combined report not found."
                ));
        return assembleCombinedReport(report, ctx.job(), ctx.document());
    }

    public CombinedReportResponse getCombinedReportById(
            VeriTextUserPrincipal currentUser,
            UUID reportId,
            HttpServletRequest request
    ) {
        CombinedReportEntity report = combinedReportRepository.findById(reportId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "ERR_REPORT_NOT_FOUND",
                        "Combined report not found."
                ));
        AuthorizedJobContext ctx = loadAuthorizedJob(currentUser, report.jobId(), request, "REPORT_READ_DENIED");
        requireCompleted(ctx.job());
        return assembleCombinedReport(report, ctx.job(), ctx.document());
    }

    public PagedResponse<AdminJobResponse> listAdminJobs(JobStatus statusFilter, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PagedResponse<ProcessingJobRepository.AdminJobProjection> raw =
                processingJobRepository.findAllJobs(statusFilter, safePage, safeSize);
        List<AdminJobResponse> mapped = raw.content().stream()
                .map(row -> new AdminJobResponse(
                        row.jobId(),
                        row.documentId(),
                        row.initiatedByUserId(),
                        row.jobStatus(),
                        row.failureCode(),
                        row.failureMessage(),
                        row.declaredExtension(),
                        row.fileSizeBytes(),
                        row.createdAt(),
                        row.startedAt(),
                        row.completedAt(),
                        row.durationMs()
                ))
                .toList();
        return new PagedResponse<>(mapped, raw.page(), raw.size(), raw.totalElements(), raw.totalPages());
    }

    private AuthorizedJobContext loadAuthorizedJob(
            VeriTextUserPrincipal currentUser,
            UUID jobId,
            HttpServletRequest request,
            String deniedActionType
    ) {
        ProcessingJobEntity job = processingJobRepository.findById(jobId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "ERR_JOB_NOT_FOUND",
                        "Processing job not found."
                ));

        UploadedDocumentRepository.DocumentDetailProjection detail = uploadedDocumentRepository
                .findActiveDetailById(job.documentId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "ERR_DOCUMENT_NOT_FOUND",
                        "Associated document not found."
                ));

        if (!documentAccessPolicy.canAccessDocumentContent(
                currentUser.getUserId(),
                currentUser.getRoleName(),
                detail.ownerUserId(),
                detail.authorizedReviewerId()
        )) {
            auditService.recordEvent(
                    currentUser.getUserId(),
                    currentUser.getRoleName().name(),
                    deniedActionType,
                    "ProcessingJob",
                    jobId,
                    "DENIED",
                    request,
                    "Unauthorized access attempt to job or report"
            );
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ERR_ACCESS_DENIED",
                    "You do not have permission to access results for this document."
            );
        }

        return new AuthorizedJobContext(job, detail);
    }

    private static void requireCompleted(ProcessingJobEntity job) {
        if (job.jobStatus() == JobStatus.FAILED) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "ERR_ANALYSIS_FAILED",
                    job.failureMessage() != null ? job.failureMessage() : "Analysis job failed."
            );
        }
        if (job.jobStatus() != JobStatus.COMPLETED) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "ERR_RESULTS_NOT_READY",
                    "Analysis results are not available until processing completes."
            );
        }
    }

    private PlagiarismResultResponse loadPlagiarismResponse(UUID jobId) {
        PlagiarismResultEntity result = plagiarismResultRepository.findByJobId(jobId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "ERR_RESULT_NOT_FOUND",
                        "Plagiarism result not found."
                ));
        List<PlagiarismMatchResponse> matches = plagiarismResultRepository
                .findMatchesWithSourceByResultId(result.plagiarismResultId())
                .stream()
                .map(m -> new PlagiarismMatchResponse(
                        m.matchId(),
                        m.externalDocCode(),
                        m.sourceTitle(),
                        m.matchSimilarityPct(),
                        m.submittedStartOffset(),
                        m.submittedEndOffset(),
                        m.matchedExcerpt()
                ))
                .toList();

        return new PlagiarismResultResponse(
                result.plagiarismResultId(),
                result.jobId(),
                result.overallSimilarityPct(),
                result.similarityBand(),
                result.corpusDocCount(),
                result.corpusScopeNotice(),
                result.algorithmVersion(),
                matches
        );
    }

    private AiAssessmentResultResponse loadAiResponse(UUID jobId) {
        AiAssessmentResultEntity result = aiAssessmentResultRepository.findByJobId(jobId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "ERR_RESULT_NOT_FOUND",
                        "AI assessment result not found."
                ));
        Map<String, Object> breakdown;
        try {
            breakdown = objectMapper.readValue(result.signalBreakdownJson(), MAP_TYPE);
        } catch (JacksonException ex) {
            breakdown = Map.of();
        }
        return new AiAssessmentResultResponse(
                result.aiResultId(),
                result.jobId(),
                result.aiLikelihoodScore(),
                result.likelihoodBand(),
                breakdown,
                result.probabilisticDisclaimer(),
                result.modelVersion()
        );
    }

    private CombinedReportResponse assembleCombinedReport(
            CombinedReportEntity report,
            ProcessingJobEntity job,
            UploadedDocumentRepository.DocumentDetailProjection doc
    ) {
        PlagiarismResultResponse plagiarism = loadPlagiarismResponse(job.jobId());
        AiAssessmentResultResponse ai = loadAiResponse(job.jobId());
        CombinedReportResponse.DocumentInfo docInfo = new CombinedReportResponse.DocumentInfo(
                doc.documentId(),
                doc.documentTitle(),
                doc.courseOrContextTag(),
                doc.originalFilename(),
                doc.declaredExtension(),
                doc.wordCount(),
                doc.characterCount(),
                doc.sha256Checksum(),
                doc.uploadedAt()
        );
        return new CombinedReportResponse(
                report.reportId(),
                report.jobId(),
                job.jobStatus(),
                job.durationMs(),
                report.generatedAt(),
                report.reportFormat(),
                report.humanReviewNotice(),
                docInfo,
                plagiarism,
                ai
        );
    }

    private record AuthorizedJobContext(
            ProcessingJobEntity job,
            UploadedDocumentRepository.DocumentDetailProjection document
    ) {
    }
}

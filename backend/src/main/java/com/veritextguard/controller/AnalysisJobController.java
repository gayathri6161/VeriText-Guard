package com.veritextguard.controller;

import com.veritextguard.dto.AiAssessmentResultResponse;
import com.veritextguard.dto.CombinedReportResponse;
import com.veritextguard.dto.PlagiarismResultResponse;
import com.veritextguard.dto.ProcessingJobResponse;
import com.veritextguard.security.VeriTextUserPrincipal;
import com.veritextguard.service.AnalysisOrchestrationService;
import com.veritextguard.service.ReportQueryService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class AnalysisJobController {

    private final AnalysisOrchestrationService orchestrationService;
    private final ReportQueryService reportQueryService;

    public AnalysisJobController(
            AnalysisOrchestrationService orchestrationService,
            ReportQueryService reportQueryService
    ) {
        this.orchestrationService = orchestrationService;
        this.reportQueryService = reportQueryService;
    }

    @PostMapping("/documents/{documentId}/analyze")
    @PreAuthorize("hasAnyRole('STUDENT', 'FACULTY')")
    public ResponseEntity<ProcessingJobResponse> startAnalysis(
            @AuthenticationPrincipal VeriTextUserPrincipal currentUser,
            @PathVariable UUID documentId,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(orchestrationService.initiateAnalysis(currentUser, documentId, request));
    }

    @GetMapping("/jobs/{jobId}")
    @PreAuthorize("hasAnyRole('STUDENT', 'FACULTY')")
    public ResponseEntity<ProcessingJobResponse> getJobStatus(
            @AuthenticationPrincipal VeriTextUserPrincipal currentUser,
            @PathVariable UUID jobId,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(reportQueryService.getJobStatus(currentUser, jobId, request));
    }

    @GetMapping("/jobs/{jobId}/plagiarism-result")
    @PreAuthorize("hasAnyRole('STUDENT', 'FACULTY')")
    public ResponseEntity<PlagiarismResultResponse> getPlagiarismResult(
            @AuthenticationPrincipal VeriTextUserPrincipal currentUser,
            @PathVariable UUID jobId,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(reportQueryService.getPlagiarismResultByJobId(currentUser, jobId, request));
    }

    @GetMapping("/jobs/{jobId}/ai-result")
    @PreAuthorize("hasAnyRole('STUDENT', 'FACULTY')")
    public ResponseEntity<AiAssessmentResultResponse> getAiResult(
            @AuthenticationPrincipal VeriTextUserPrincipal currentUser,
            @PathVariable UUID jobId,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(reportQueryService.getAiResultByJobId(currentUser, jobId, request));
    }

    @GetMapping("/jobs/{jobId}/report")
    @PreAuthorize("hasAnyRole('STUDENT', 'FACULTY')")
    public ResponseEntity<CombinedReportResponse> getCombinedReportByJob(
            @AuthenticationPrincipal VeriTextUserPrincipal currentUser,
            @PathVariable UUID jobId,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(reportQueryService.getCombinedReportByJobId(currentUser, jobId, request));
    }
}

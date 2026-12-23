package com.veritextguard.dto;

import com.veritextguard.entity.JobStatus;
import com.veritextguard.entity.ReportFormat;

import java.time.Instant;
import java.util.UUID;

public record CombinedReportResponse(
        UUID reportId,
        UUID jobId,
        JobStatus processingStatus,
        Long durationMs,
        Instant generatedAt,
        ReportFormat reportFormat,
        String humanReviewNotice,
        DocumentInfo documentInfo,
        PlagiarismResultResponse plagiarismAssessment,
        AiAssessmentResultResponse aiAssessment
) {
    public record DocumentInfo(
            UUID documentId,
            String documentTitle,
            String courseOrContextTag,
            String originalFilename,
            String declaredExtension,
            Integer wordCount,
            Integer characterCount,
            String sha256Checksum,
            Instant uploadedAt
    ) {
    }
}

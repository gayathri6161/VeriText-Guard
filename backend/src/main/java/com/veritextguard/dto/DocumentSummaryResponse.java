package com.veritextguard.dto;

import com.veritextguard.entity.ExtractionStatus;
import com.veritextguard.entity.ValidationStatus;

import java.time.Instant;
import java.util.UUID;

public record DocumentSummaryResponse(
        UUID documentId,
        UUID ownerUserId,
        UUID authorizedReviewerId,
        String documentTitle,
        String courseOrContextTag,
        String originalFilename,
        String declaredExtension,
        long fileSizeBytes,
        ValidationStatus validationStatus,
        ExtractionStatus extractionStatus,
        Integer wordCount,
        Instant uploadedAt
) {
}

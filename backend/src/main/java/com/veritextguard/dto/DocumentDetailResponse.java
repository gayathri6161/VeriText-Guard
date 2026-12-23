package com.veritextguard.dto;

import com.veritextguard.entity.ExtractionStatus;
import com.veritextguard.entity.ValidationStatus;

import java.time.Instant;
import java.util.UUID;

public record DocumentDetailResponse(
        UUID documentId,
        UUID ownerUserId,
        UUID authorizedReviewerId,
        String documentTitle,
        String courseOrContextTag,
        String originalFilename,
        String declaredExtension,
        String detectedMimeType,
        long fileSizeBytes,
        String sha256Checksum,
        ValidationStatus validationStatus,
        ExtractionStatus extractionStatus,
        String extractionMethod,
        Integer wordCount,
        Integer characterCount,
        Instant retentionExpiresAt,
        Instant uploadedAt,
        Instant extractedAt
) {
}

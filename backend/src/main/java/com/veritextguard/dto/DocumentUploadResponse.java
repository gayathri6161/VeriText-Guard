package com.veritextguard.dto;

import com.veritextguard.entity.ExtractionStatus;
import com.veritextguard.entity.ValidationStatus;

import java.time.Instant;
import java.util.UUID;

public record DocumentUploadResponse(
        UUID documentId,
        String documentTitle,
        String originalFilename,
        String declaredExtension,
        long fileSizeBytes,
        String sha256Checksum,
        ValidationStatus validationStatus,
        ExtractionStatus extractionStatus,
        int wordCount,
        Instant uploadedAt
) {
}

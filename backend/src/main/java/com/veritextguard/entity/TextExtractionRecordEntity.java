package com.veritextguard.entity;

import java.time.Instant;
import java.util.UUID;

public record TextExtractionRecordEntity(
        UUID extractionId,
        UUID documentId,
        String extractedText,
        int wordCount,
        int characterCount,
        ExtractionStatus extractionStatus,
        String extractionMethod,
        String errorDetail,
        Instant extractedAt
) {
}

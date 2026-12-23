package com.veritextguard.entity;

import java.time.Instant;
import java.util.UUID;

public record UploadedDocumentEntity(
        UUID documentId,
        UUID ownerUserId,
        UUID authorizedReviewerId,
        String storageKey,
        String sha256Checksum,
        ValidationStatus validationStatus,
        Instant retentionExpiresAt,
        Instant uploadedAt,
        Instant deletedAt
) {
}

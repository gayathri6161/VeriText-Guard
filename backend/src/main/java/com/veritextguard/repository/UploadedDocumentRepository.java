package com.veritextguard.repository;

import com.veritextguard.dto.PagedResponse;
import com.veritextguard.entity.ExtractionStatus;
import com.veritextguard.entity.RoleName;
import com.veritextguard.entity.UploadedDocumentEntity;
import com.veritextguard.entity.ValidationStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UploadedDocumentRepository {

    UploadedDocumentEntity save(UploadedDocumentEntity document);

    Optional<UploadedDocumentEntity> findActiveById(UUID documentId);

    Optional<UploadedDocumentEntity> findActiveByOwnerAndSha256(UUID ownerUserId, String sha256Checksum);

    PagedResponse<DocumentSummaryProjection> findAccessibleDocuments(
            UUID currentUserId,
            RoleName currentRole,
            String search,
            int page,
            int size
    );

    Optional<DocumentDetailProjection> findActiveDetailById(UUID documentId);

    boolean updateAuthorizedReviewer(UUID documentId, UUID reviewerId);

    boolean softDelete(UUID documentId, Instant deletedAt);

    List<String> findDeletedStorageKeys();

    boolean existsActiveByStorageKey(String storageKey);

    List<ExpiredDocumentRef> findExpiredActiveDocuments(Instant now);

    record ExpiredDocumentRef(UUID documentId, String storageKey) {
    }

    record DocumentSummaryProjection(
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

    record DocumentDetailProjection(
            UUID documentId,
            UUID ownerUserId,
            UUID authorizedReviewerId,
            String storageKey,
            String sha256Checksum,
            ValidationStatus validationStatus,
            Instant retentionExpiresAt,
            Instant uploadedAt,
            String documentTitle,
            String courseOrContextTag,
            String originalFilename,
            String declaredExtension,
            String detectedMimeType,
            long fileSizeBytes,
            String languageHint,
            ExtractionStatus extractionStatus,
            String extractionMethod,
            Integer wordCount,
            Integer characterCount,
            Instant extractedAt
    ) {
    }
}

package com.veritextguard.service;

import com.veritextguard.config.AnalysisProperties;
import com.veritextguard.config.RuntimeConfigService;
import com.veritextguard.config.StorageProperties;
import com.veritextguard.config.UploadProperties;
import com.veritextguard.dto.DocumentDetailResponse;
import com.veritextguard.dto.DocumentSummaryResponse;
import com.veritextguard.dto.DocumentUploadResponse;
import com.veritextguard.dto.PagedResponse;
import com.veritextguard.dto.ShareReviewerRequest;
import com.veritextguard.entity.AccountStatus;
import com.veritextguard.entity.DocumentMetadataEntity;
import com.veritextguard.entity.RoleName;
import com.veritextguard.entity.TextExtractionRecordEntity;
import com.veritextguard.entity.UploadedDocumentEntity;
import com.veritextguard.entity.UserEntity;
import com.veritextguard.entity.ValidationStatus;
import com.veritextguard.exception.ApiException;
import com.veritextguard.repository.DocumentMetadataRepository;
import com.veritextguard.repository.PlagiarismResultRepository;
import com.veritextguard.repository.TextExtractionRepository;
import com.veritextguard.repository.UploadedDocumentRepository;
import com.veritextguard.repository.UserRepository;
import com.veritextguard.security.VeriTextUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Coordinates document upload validation, text extraction, role-isolated retrieval,
 * explicit Faculty sharing (ASM-05), and transactional storage/database deletion purge.
 */
@Service
public class DocumentService {

    private final UploadedDocumentRepository uploadedDocumentRepository;
    private final DocumentMetadataRepository documentMetadataRepository;
    private final TextExtractionRepository textExtractionRepository;
    private final PlagiarismResultRepository plagiarismResultRepository;
    private final UserRepository userRepository;
    private final FileValidationService fileValidationService;
    private final TextExtractionService textExtractionService;
    private final FileStorageService fileStorageService;
    private final DocumentAccessPolicy documentAccessPolicy;
    private final AuditService auditService;
    private final RuntimeConfigService runtimeConfigService;
    private final TransactionTemplate transactionTemplate;

    public DocumentService(
            UploadedDocumentRepository uploadedDocumentRepository,
            DocumentMetadataRepository documentMetadataRepository,
            TextExtractionRepository textExtractionRepository,
            PlagiarismResultRepository plagiarismResultRepository,
            UserRepository userRepository,
            FileValidationService fileValidationService,
            TextExtractionService textExtractionService,
            FileStorageService fileStorageService,
            DocumentAccessPolicy documentAccessPolicy,
            AuditService auditService,
            UploadProperties uploadProperties,
            PlatformTransactionManager transactionManager
    ) {
        this(
                uploadedDocumentRepository,
                documentMetadataRepository,
                textExtractionRepository,
                plagiarismResultRepository,
                userRepository,
                fileValidationService,
                textExtractionService,
                fileStorageService,
                documentAccessPolicy,
                auditService,
                RuntimeConfigService.fromProperties(
                        uploadProperties,
                        new AnalysisProperties(50, 50_000, 15, null, null, null),
                        new StorageProperties(null, 60, 60, 3_600_000L)
                ),
                transactionManager
        );
    }

    @Autowired
    public DocumentService(
            UploadedDocumentRepository uploadedDocumentRepository,
            DocumentMetadataRepository documentMetadataRepository,
            TextExtractionRepository textExtractionRepository,
            PlagiarismResultRepository plagiarismResultRepository,
            UserRepository userRepository,
            FileValidationService fileValidationService,
            TextExtractionService textExtractionService,
            FileStorageService fileStorageService,
            DocumentAccessPolicy documentAccessPolicy,
            AuditService auditService,
            RuntimeConfigService runtimeConfigService,
            PlatformTransactionManager transactionManager
    ) {
        this.uploadedDocumentRepository = uploadedDocumentRepository;
        this.documentMetadataRepository = documentMetadataRepository;
        this.textExtractionRepository = textExtractionRepository;
        this.plagiarismResultRepository = plagiarismResultRepository;
        this.userRepository = userRepository;
        this.fileValidationService = fileValidationService;
        this.textExtractionService = textExtractionService;
        this.fileStorageService = fileStorageService;
        this.documentAccessPolicy = documentAccessPolicy;
        this.auditService = auditService;
        this.runtimeConfigService = runtimeConfigService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public DocumentUploadResponse uploadDocument(
            VeriTextUserPrincipal currentUser,
            MultipartFile file,
            String rawTitle,
            String rawContextTag,
            HttpServletRequest request
    ) {
        if (currentUser.getRoleName() == RoleName.ROLE_ADMIN) {
            auditService.recordEvent(
                    currentUser.getUserId(),
                    currentUser.getRoleName().name(),
                    "DOC_UPLOAD_FORBIDDEN",
                    "UploadedDocument",
                    null,
                    "DENIED",
                    request,
                    "Administrators cannot upload academic documents"
            );
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ERR_ACCESS_DENIED",
                    "Only Student and Faculty users can upload documents."
            );
        }

        FileValidationService.ValidatedUpload validated = fileValidationService.validate(file);
        String documentTitle = resolveDocumentTitle(rawTitle, validated.originalFilename());
        String courseOrContextTag = normalizeContextTag(rawContextTag);

        uploadedDocumentRepository.findActiveByOwnerAndSha256(currentUser.getUserId(), validated.sha256Checksum())
                .ifPresent(existing -> {
                    throw new ApiException(
                            HttpStatus.CONFLICT,
                            "ERR_DUPLICATE_UPLOAD",
                            "An identical document has already been uploaded by your account.",
                            Map.of("existingDocumentId", existing.documentId().toString())
                    );
                });

        TextExtractionService.ExtractionOutcome extraction = textExtractionService.extractAndValidate(
                validated.declaredExtension(),
                validated.content()
        );

        UUID documentId = UUID.randomUUID();
        Instant now = Instant.now();
        // Retention updates apply strictly to new uploads; existing retention_expires_at rows remain untouched.
        Instant retentionExpiresAt = now.plus(runtimeConfigService.getSnapshot().retentionDays(), ChronoUnit.DAYS);

        try {
            return transactionTemplate.execute(status -> {
                String storageKey = fileStorageService.store(
                        documentId,
                        validated.declaredExtension(),
                        validated.content(),
                        now
                );

                if (TransactionSynchronizationManager.isSynchronizationActive()) {
                    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                        @Override
                        public void afterCompletion(int txStatus) {
                            if (txStatus != STATUS_COMMITTED) {
                                fileStorageService.deleteIfExists(storageKey);
                            }
                        }
                    });
                }

                UploadedDocumentEntity docEntity = new UploadedDocumentEntity(
                        documentId,
                        currentUser.getUserId(),
                        null,
                        storageKey,
                        validated.sha256Checksum(),
                        ValidationStatus.VALIDATED,
                        retentionExpiresAt,
                        now,
                        null
                );
                uploadedDocumentRepository.save(docEntity);

                DocumentMetadataEntity metadataEntity = new DocumentMetadataEntity(
                        UUID.randomUUID(),
                        documentId,
                        documentTitle,
                        courseOrContextTag,
                        validated.originalFilename(),
                        validated.declaredExtension(),
                        validated.detectedMimeType(),
                        validated.fileSizeBytes(),
                        "en"
                );
                documentMetadataRepository.save(metadataEntity);

                TextExtractionRecordEntity extractionEntity = new TextExtractionRecordEntity(
                        UUID.randomUUID(),
                        documentId,
                        extraction.extractedText(),
                        extraction.wordCount(),
                        extraction.characterCount(),
                        extraction.extractionStatus(),
                        extraction.extractionMethod(),
                        null,
                        now
                );
                textExtractionRepository.save(extractionEntity);

                auditService.recordEvent(
                        currentUser.getUserId(),
                        currentUser.getRoleName().name(),
                        "DOC_UPLOADED",
                        "UploadedDocument",
                        documentId,
                        "SUCCESS",
                        request,
                        "Uploaded " + validated.declaredExtension() + " document (" + extraction.wordCount() + " words)"
                );

                return new DocumentUploadResponse(
                        documentId,
                        documentTitle,
                        validated.originalFilename(),
                        validated.declaredExtension(),
                        validated.fileSizeBytes(),
                        validated.sha256Checksum(),
                        ValidationStatus.VALIDATED,
                        extraction.extractionStatus(),
                        extraction.wordCount(),
                        now
                );
            });
        } catch (DataIntegrityViolationException ex) {
            UUID existingId = uploadedDocumentRepository
                    .findActiveByOwnerAndSha256(currentUser.getUserId(), validated.sha256Checksum())
                    .map(UploadedDocumentEntity::documentId)
                    .orElse(null);
            Map<String, Object> details = existingId != null
                    ? Map.of("existingDocumentId", existingId.toString())
                    : Map.of();
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "ERR_DUPLICATE_UPLOAD",
                    "An identical document has already been uploaded by your account.",
                    details
            );
        }
    }

    public PagedResponse<DocumentSummaryResponse> listAccessibleDocuments(
            VeriTextUserPrincipal currentUser,
            String search,
            int page,
            int size,
            HttpServletRequest request
    ) {
        if (currentUser.getRoleName() == RoleName.ROLE_ADMIN) {
            auditService.recordEvent(
                    currentUser.getUserId(),
                    currentUser.getRoleName().name(),
                    "DOC_LIST_FORBIDDEN",
                    "UploadedDocument",
                    null,
                    "DENIED",
                    request,
                    "Administrator denied access to user document listing"
            );
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ERR_ACCESS_DENIED",
                    "Administrators cannot browse uploaded academic document contents."
            );
        }

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PagedResponse<UploadedDocumentRepository.DocumentSummaryProjection> raw =
                uploadedDocumentRepository.findAccessibleDocuments(
                        currentUser.getUserId(),
                        currentUser.getRoleName(),
                        search,
                        safePage,
                        safeSize
                );

        List<DocumentSummaryResponse> content = raw.content().stream()
                .map(row -> new DocumentSummaryResponse(
                        row.documentId(),
                        row.ownerUserId(),
                        row.authorizedReviewerId(),
                        row.documentTitle(),
                        row.courseOrContextTag(),
                        row.originalFilename(),
                        row.declaredExtension(),
                        row.fileSizeBytes(),
                        row.validationStatus(),
                        row.extractionStatus(),
                        row.wordCount(),
                        row.uploadedAt()
                ))
                .toList();

        return new PagedResponse<>(content, raw.page(), raw.size(), raw.totalElements(), raw.totalPages());
    }

    public DocumentDetailResponse getDocumentDetail(
            VeriTextUserPrincipal currentUser,
            UUID documentId,
            HttpServletRequest request
    ) {
        UploadedDocumentRepository.DocumentDetailProjection detail = uploadedDocumentRepository
                .findActiveDetailById(documentId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "ERR_DOCUMENT_NOT_FOUND",
                        "Document not found."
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
                    "DOC_READ_DENIED",
                    "UploadedDocument",
                    documentId,
                    "DENIED",
                    request,
                    "Unauthorized attempt to read document details"
            );
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ERR_ACCESS_DENIED",
                    "You do not have permission to access this document."
            );
        }

        return mapDetail(detail);
    }

    public DocumentDetailResponse updateReviewerSharing(
            VeriTextUserPrincipal currentUser,
            UUID documentId,
            ShareReviewerRequest shareRequest,
            HttpServletRequest request
    ) {
        UploadedDocumentEntity doc = uploadedDocumentRepository.findActiveById(documentId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "ERR_DOCUMENT_NOT_FOUND",
                        "Document not found."
                ));

        if (!documentAccessPolicy.canShareDocumentWithReviewer(
                currentUser.getUserId(),
                currentUser.getRoleName(),
                doc.ownerUserId()
        )) {
            auditService.recordEvent(
                    currentUser.getUserId(),
                    currentUser.getRoleName().name(),
                    "DOC_SHARE_DENIED",
                    "UploadedDocument",
                    documentId,
                    "DENIED",
                    request,
                    "Unauthorized attempt to modify reviewer sharing"
            );
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ERR_ACCESS_DENIED",
                    "Only the student document owner can share or revoke reviewer access."
            );
        }

        UUID reviewerId = shareRequest != null ? shareRequest.reviewerUserId() : null;
        if (reviewerId != null) {
            UserEntity reviewer = userRepository.findById(reviewerId)
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.BAD_REQUEST,
                            "ERR_INVALID_REVIEWER",
                            "Selected faculty reviewer account does not exist."
                    ));
            if (reviewer.roleName() != RoleName.ROLE_FACULTY || reviewer.accountStatus() != AccountStatus.ACTIVE) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "ERR_INVALID_REVIEWER",
                        "Reviewer must be an active approved Faculty/Reviewer account."
                );
            }
        }

        uploadedDocumentRepository.updateAuthorizedReviewer(documentId, reviewerId);
        auditService.recordEvent(
                currentUser.getUserId(),
                currentUser.getRoleName().name(),
                reviewerId != null ? "DOC_SHARED_WITH_REVIEWER" : "DOC_REVIEWER_REVOKED",
                "UploadedDocument",
                documentId,
                "SUCCESS",
                request,
                reviewerId != null ? "Shared document with faculty reviewer " + reviewerId : "Revoked faculty reviewer access"
        );

        return uploadedDocumentRepository.findActiveDetailById(documentId)
                .map(this::mapDetail)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "ERR_DOCUMENT_NOT_FOUND",
                        "Document not found."
                ));
    }

    public void deleteDocument(
            VeriTextUserPrincipal currentUser,
            UUID documentId,
            HttpServletRequest request
    ) {
        UploadedDocumentEntity doc = uploadedDocumentRepository.findActiveById(documentId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "ERR_DOCUMENT_NOT_FOUND",
                        "Document not found."
                ));

        boolean isOwner = currentUser.getRoleName() != RoleName.ROLE_ADMIN
                && doc.ownerUserId().equals(currentUser.getUserId());
        if (!isOwner) {
            auditService.recordEvent(
                    currentUser.getUserId(),
                    currentUser.getRoleName().name(),
                    "DOC_DELETE_DENIED",
                    "UploadedDocument",
                    documentId,
                    "DENIED",
                    request,
                    "Unauthorized attempt to delete document"
            );
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ERR_ACCESS_DENIED",
                    "Only the document owner can delete this document."
            );
        }

        transactionTemplate.executeWithoutResult(status -> {
            boolean deleted = uploadedDocumentRepository.softDelete(documentId, Instant.now());
            if (!deleted) {
                throw new ApiException(
                        HttpStatus.NOT_FOUND,
                        "ERR_DOCUMENT_NOT_FOUND",
                        "Document not found."
                );
            }
            textExtractionRepository.purgeExtractedTextByDocumentId(documentId);
            plagiarismResultRepository.purgeMatchedExcerptsByDocumentId(documentId);
            auditService.recordEvent(
                    currentUser.getUserId(),
                    currentUser.getRoleName().name(),
                    "DOC_DELETED",
                    "UploadedDocument",
                    documentId,
                    "SUCCESS",
                    request,
                    "Soft-deleted document and purged extracted text"
            );

            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        fileStorageService.deleteIfExists(doc.storageKey());
                    }
                });
            } else {
                fileStorageService.deleteIfExists(doc.storageKey());
            }
        });
    }

    private DocumentDetailResponse mapDetail(UploadedDocumentRepository.DocumentDetailProjection detail) {
        return new DocumentDetailResponse(
                detail.documentId(),
                detail.ownerUserId(),
                detail.authorizedReviewerId(),
                detail.documentTitle(),
                detail.courseOrContextTag(),
                detail.originalFilename(),
                detail.declaredExtension(),
                detail.detectedMimeType(),
                detail.fileSizeBytes(),
                detail.sha256Checksum(),
                detail.validationStatus(),
                detail.extractionStatus(),
                detail.extractionMethod(),
                detail.wordCount(),
                detail.characterCount(),
                detail.retentionExpiresAt(),
                detail.uploadedAt(),
                detail.extractedAt()
        );
    }

    private String resolveDocumentTitle(String rawTitle, String originalFilename) {
        if (StringUtils.hasText(rawTitle)) {
            String trimmed = rawTitle.trim();
            if (trimmed.length() > 200) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "ERR_VALIDATION_FAILED",
                        "Document title cannot exceed 200 characters.",
                        Map.of("documentTitle", "must not exceed 200 characters")
                );
            }
            return trimmed;
        }
        int dotIdx = originalFilename.lastIndexOf('.');
        String base = dotIdx > 0 ? originalFilename.substring(0, dotIdx) : originalFilename;
        return base.length() > 200 ? base.substring(0, 200) : base;
    }

    private String normalizeContextTag(String rawContextTag) {
        if (!StringUtils.hasText(rawContextTag)) {
            return null;
        }
        String trimmed = rawContextTag.trim();
        if (trimmed.length() > 80) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_VALIDATION_FAILED",
                    "Course or context tag cannot exceed 80 characters.",
                    Map.of("courseOrContextTag", "must not exceed 80 characters")
            );
        }
        return trimmed;
    }
}

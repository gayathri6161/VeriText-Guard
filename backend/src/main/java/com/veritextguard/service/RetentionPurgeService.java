package com.veritextguard.service;

import com.veritextguard.repository.PlagiarismResultRepository;
import com.veritextguard.repository.TextExtractionRepository;
import com.veritextguard.repository.UploadedDocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;

/**
 * Enforces configured document retention limits (NFR-PRIV-02, ASM-10) by purging
 * expired documents transactionally and removing physical binaries only after commit.
 */
@Service
public class RetentionPurgeService {

    private static final Logger log = LoggerFactory.getLogger(RetentionPurgeService.class);

    private final UploadedDocumentRepository uploadedDocumentRepository;
    private final TextExtractionRepository textExtractionRepository;
    private final PlagiarismResultRepository plagiarismResultRepository;
    private final FileStorageService fileStorageService;
    private final AuditService auditService;
    private final TransactionTemplate transactionTemplate;

    public RetentionPurgeService(
            UploadedDocumentRepository uploadedDocumentRepository,
            TextExtractionRepository textExtractionRepository,
            PlagiarismResultRepository plagiarismResultRepository,
            FileStorageService fileStorageService,
            AuditService auditService,
            PlatformTransactionManager transactionManager
    ) {
        this.uploadedDocumentRepository = uploadedDocumentRepository;
        this.textExtractionRepository = textExtractionRepository;
        this.plagiarismResultRepository = plagiarismResultRepository;
        this.fileStorageService = fileStorageService;
        this.auditService = auditService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Scheduled(fixedDelayString = "${app.upload.retention-purge-interval-ms:3600000}")
    public int purgeExpiredDocuments() {
        List<UploadedDocumentRepository.ExpiredDocumentRef> expired;
        try {
            expired = uploadedDocumentRepository.findExpiredActiveDocuments(Instant.now());
        } catch (DataAccessException ex) {
            log.debug("Skipping scheduled retention purge because database is unavailable.");
            return 0;
        }

        int purgedCount = 0;
        for (UploadedDocumentRepository.ExpiredDocumentRef ref : expired) {
            try {
                boolean purged = Boolean.TRUE.equals(transactionTemplate.execute(status -> {
                    Instant now = Instant.now();
                    if (!uploadedDocumentRepository.softDelete(ref.documentId(), now)) {
                        return false;
                    }
                    textExtractionRepository.purgeExtractedTextByDocumentId(ref.documentId());
                    plagiarismResultRepository.purgeMatchedExcerptsByDocumentId(ref.documentId());
                    auditService.recordEvent(
                            null,
                            "ANONYMOUS",
                            "DOC_RETENTION_EXPIRED",
                            "UploadedDocument",
                            ref.documentId(),
                            "SUCCESS",
                            null,
                            "Document purged automatically after retention window expired"
                    );

                    if (TransactionSynchronizationManager.isSynchronizationActive()) {
                        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                            @Override
                            public void afterCommit() {
                                fileStorageService.deleteIfExists(ref.storageKey());
                            }
                        });
                    } else {
                        fileStorageService.deleteIfExists(ref.storageKey());
                    }
                    return true;
                }));
                if (purged) {
                    purgedCount++;
                }
            } catch (DataAccessException ex) {
                log.warn("Failed to purge expired documentId={}: {}", ref.documentId(), ex.getMessage());
            }
        }

        if (purgedCount > 0) {
            log.info("Retention purge removed {} expired document(s).", purgedCount);
        }
        return purgedCount;
    }
}

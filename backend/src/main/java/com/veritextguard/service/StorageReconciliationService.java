package com.veritextguard.service;

import com.veritextguard.config.StorageProperties;
import com.veritextguard.repository.UploadedDocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Reconciles soft-deleted database documents, crash-orphaned permanent uploads
 * older than the configured grace period, and stale staging files with disk storage.
 */
@Service
public class StorageReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(StorageReconciliationService.class);

    private final UploadedDocumentRepository uploadedDocumentRepository;
    private final FileStorageService fileStorageService;
    private final StorageProperties storageProperties;

    public StorageReconciliationService(
            UploadedDocumentRepository uploadedDocumentRepository,
            FileStorageService fileStorageService,
            StorageProperties storageProperties
    ) {
        this.uploadedDocumentRepository = uploadedDocumentRepository;
        this.fileStorageService = fileStorageService;
        this.storageProperties = storageProperties;
    }

    @Scheduled(fixedDelayString = "${app.storage.reconciliation-interval-ms:3600000}")
    public int reconcileDeletedAndStaleFiles() {
        int removed = 0;
        try {
            List<String> deletedKeys = uploadedDocumentRepository.findDeletedStorageKeys();
            for (String key : deletedKeys) {
                if (!uploadedDocumentRepository.existsActiveByStorageKey(key)
                        && fileStorageService.deleteIfExists(key)) {
                    removed++;
                }
            }

            Instant orphanCutoff = Instant.now().minus(Duration.ofMinutes(storageProperties.orphanGraceMinutes()));
            List<FileStorageService.StoredFileInfo> storedFiles = fileStorageService.listStoredUploadFiles();
            for (FileStorageService.StoredFileInfo file : storedFiles) {
                if (!file.lastModifiedAt().isBefore(orphanCutoff)) {
                    continue;
                }
                if (!uploadedDocumentRepository.existsActiveByStorageKey(file.storageKey())
                        && fileStorageService.deleteIfExists(file.storageKey())) {
                    removed++;
                }
            }
        } catch (DataAccessException ex) {
            log.warn("Aborting storage orphan sweep because PostgreSQL reference verification failed: {}", ex.getMessage());
            return removed;
        }

        removed += fileStorageService.purgeExpiredStagingFiles(
                Duration.ofMinutes(storageProperties.stagingTtlMinutes())
        );

        if (removed > 0) {
            log.info("Storage reconciliation removed {} orphaned, deleted, or expired file(s).", removed);
        }
        return removed;
    }
}

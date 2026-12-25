package com.veritextguard.service;

import com.veritextguard.config.AnalysisProperties;
import com.veritextguard.config.RuntimeConfigService;
import com.veritextguard.config.StorageProperties;
import com.veritextguard.config.UploadProperties;
import com.veritextguard.repository.UploadedDocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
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
    private final RuntimeConfigService runtimeConfigService;

    public StorageReconciliationService(
            UploadedDocumentRepository uploadedDocumentRepository,
            FileStorageService fileStorageService,
            StorageProperties storageProperties
    ) {
        this(
                uploadedDocumentRepository,
                fileStorageService,
                storageProperties,
                RuntimeConfigService.fromProperties(
                        new UploadProperties(10_485_760L, 255, 180),
                        new AnalysisProperties(50, 50_000, 15, null, null, null),
                        storageProperties
                )
        );
    }

    @Autowired
    public StorageReconciliationService(
            UploadedDocumentRepository uploadedDocumentRepository,
            FileStorageService fileStorageService,
            StorageProperties storageProperties,
            RuntimeConfigService runtimeConfigService
    ) {
        this.uploadedDocumentRepository = uploadedDocumentRepository;
        this.fileStorageService = fileStorageService;
        this.storageProperties = storageProperties;
        this.runtimeConfigService = runtimeConfigService;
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

            Instant orphanCutoff = Instant.now().minus(
                    Duration.ofMinutes(runtimeConfigService.getSnapshot().orphanGraceMinutes())
            );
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

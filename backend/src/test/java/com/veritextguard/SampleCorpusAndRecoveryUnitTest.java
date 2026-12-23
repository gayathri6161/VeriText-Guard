package com.veritextguard;

import com.veritextguard.config.AnalysisProperties;
import com.veritextguard.config.CorpusProperties;
import com.veritextguard.config.ProcessingJobRecoveryRunner;
import com.veritextguard.config.SampleCorpusRunner;
import com.veritextguard.config.StorageProperties;
import com.veritextguard.entity.CorpusSourceType;
import com.veritextguard.entity.DatasetProvenanceEntity;
import com.veritextguard.entity.ExtractionStatus;
import com.veritextguard.entity.JobStatus;
import com.veritextguard.entity.ProcessingJobEntity;
import com.veritextguard.entity.TextExtractionRecordEntity;
import com.veritextguard.entity.UploadedDocumentEntity;
import com.veritextguard.entity.ValidationStatus;
import com.veritextguard.repository.DatasetProvenanceRepository;
import com.veritextguard.repository.PlagiarismResultRepository;
import com.veritextguard.repository.ProcessingJobRepository;
import com.veritextguard.repository.TextExtractionRepository;
import com.veritextguard.repository.UploadedDocumentRepository;
import com.veritextguard.repository.UserRepository;
import com.veritextguard.service.AnalysisWorkerService;
import com.veritextguard.service.AuditService;
import com.veritextguard.service.FileStorageService;
import com.veritextguard.service.LocalFileStorageService;
import com.veritextguard.service.RetentionPurgeService;
import com.veritextguard.service.StorageReconciliationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SampleCorpusAndRecoveryUnitTest {

    @Test
    void sampleCorpusRunnerRequiresAdminAndReportsContentConflicts() {
        UserRepository userRepository = mock(UserRepository.class);
        DatasetProvenanceRepository corpusRepository = mock(DatasetProvenanceRepository.class);
        AuditService auditService = mock(AuditService.class);

        SampleCorpusRunner runner = new SampleCorpusRunner(
                new CorpusProperties(true, "../data/sample/plagiarism-originals"),
                userRepository,
                corpusRepository,
                auditService
        );

        when(userRepository.findFirstActiveAdminId()).thenReturn(Optional.empty());
        SampleCorpusRunner.SeedSummary skipped = runner.seedSampleCorpus();
        assertThat(skipped.status()).isEqualTo("NO_ACTIVE_ADMIN");
        verify(corpusRepository, never()).save(any());

        UUID adminId = UUID.randomUUID();
        when(userRepository.findFirstActiveAdminId()).thenReturn(Optional.of(adminId));

        UUID conflictingId = UUID.randomUUID();
        when(corpusRepository.findByExternalDocCode("VTG-ORG-001")).thenReturn(Optional.of(
                new DatasetProvenanceEntity(
                        conflictingId,
                        "VTG-ORG-001",
                        "Modified Title",
                        "plagiarism-originals",
                        CorpusSourceType.SYNTHETIC,
                        "Synthetic",
                        "ref",
                        "Different tampered corpus content that does not match VTG-ORG-001.",
                        true,
                        adminId,
                        Instant.now()
                )
        ));
        when(corpusRepository.findByExternalDocCode("VTG-ORG-002")).thenReturn(Optional.empty());
        when(corpusRepository.findByExternalDocCode("VTG-ORG-003")).thenReturn(Optional.empty());
        when(corpusRepository.findByExternalDocCode("VTG-ORG-004")).thenReturn(Optional.empty());

        SampleCorpusRunner.SeedSummary summary = runner.seedSampleCorpus();
        assertThat(summary.insertedCount()).isEqualTo(3);
        assertThat(summary.conflicts()).hasSize(1);
        assertThat(summary.conflicts().get(0)).contains("VTG-ORG-001");
        verify(auditService).recordEvent(
                eq(adminId),
                eq("ROLE_ADMIN"),
                eq("CORPUS_SEED_CONFLICT"),
                eq("DatasetProvenance"),
                eq(conflictingId),
                eq("FAILURE"),
                eq(null),
                argThat(msg -> msg.contains("VTG-ORG-001"))
        );
    }

    @Test
    void jobRecoveryRunnerMarksInterruptedAndStaleJobsAndRequeuesRecentValidPending() {
        ProcessingJobRepository jobRepo = mock(ProcessingJobRepository.class);
        UploadedDocumentRepository docRepo = mock(UploadedDocumentRepository.class);
        TextExtractionRepository extractionRepo = mock(TextExtractionRepository.class);
        AnalysisWorkerService workerService = mock(AnalysisWorkerService.class);
        AuditService auditService = mock(AuditService.class);

        ProcessingJobRecoveryRunner runner = new ProcessingJobRecoveryRunner(
                jobRepo,
                docRepo,
                extractionRepo,
                workerService,
                new AnalysisProperties(50, 50_000, 15, null, null, null),
                auditService
        );

        UUID processingJobId = UUID.randomUUID();
        UUID stalePendingId = UUID.randomUUID();
        UUID validPendingId = UUID.randomUUID();
        UUID validDocId = UUID.randomUUID();
        UUID staleDocId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Instant now = Instant.now();

        ProcessingJobEntity interrupted = new ProcessingJobEntity(
                processingJobId, validDocId, userId, JobStatus.PROCESSING,
                null, null, now.minusSeconds(30), now.minusSeconds(20), null, null
        );
        ProcessingJobEntity stalePending = new ProcessingJobEntity(
                stalePendingId, staleDocId, userId, JobStatus.PENDING,
                null, null, now.minus(30, ChronoUnit.MINUTES), null, null, null
        );
        ProcessingJobEntity validPending = new ProcessingJobEntity(
                validPendingId, validDocId, userId, JobStatus.PENDING,
                null, null, now.minusSeconds(10), null, null, null
        );

        when(jobRepo.findInFlightJobs()).thenReturn(List.of(interrupted, stalePending, validPending));
        when(jobRepo.markFailedFromActive(eq(processingJobId), eq("ERR_SERVER_RESTART_INTERRUPTED"), any(), any(), any()))
                .thenReturn(true);
        when(docRepo.findActiveById(staleDocId)).thenReturn(Optional.of(new UploadedDocumentEntity(
                staleDocId, userId, null, "uploads/2026/12/a.txt", "a".repeat(64),
                ValidationStatus.VALIDATED, now.plusSeconds(3600), now, null
        )));
        when(docRepo.findActiveById(validDocId)).thenReturn(Optional.of(new UploadedDocumentEntity(
                validDocId, userId, null, "uploads/2026/12/b.txt", "b".repeat(64),
                ValidationStatus.VALIDATED, now.plusSeconds(3600), now, null
        )));
        when(extractionRepo.findByDocumentId(staleDocId)).thenReturn(Optional.of(new TextExtractionRecordEntity(
                UUID.randomUUID(), staleDocId, "text", 60, 300, ExtractionStatus.SUCCESS, "utf8", null, now
        )));
        when(extractionRepo.findByDocumentId(validDocId)).thenReturn(Optional.of(new TextExtractionRecordEntity(
                UUID.randomUUID(), validDocId, "text", 60, 300, ExtractionStatus.SUCCESS, "utf8", null, now
        )));
        when(jobRepo.markFailedFromActive(eq(stalePendingId), eq("ERR_STALE_JOB_EXPIRED"), any(), any(), any()))
                .thenReturn(true);

        ProcessingJobRecoveryRunner.RecoverySummary summary = runner.recoverInFlightJobs();
        assertThat(summary.failedInterrupted()).isEqualTo(1);
        assertThat(summary.failedStaleOrDeleted()).isEqualTo(1);
        assertThat(summary.requeuedPending()).isEqualTo(1);
        verify(workerService).processJobAsync(validPendingId);
    }

    @Test
    void storageReconciliationHandlesOrphansGracePeriodAndDbOutagesSafely(@TempDir Path tempDir) throws Exception {
        Path activeFile = tempDir.resolve("uploads/2026/12/active.txt");
        Path deletedFile = tempDir.resolve("uploads/2026/12/deleted.txt");
        Path recentOrphan = tempDir.resolve("uploads/2026/12/recent-orphan.txt");
        Path oldOrphan = tempDir.resolve("uploads/2026/12/old-orphan.txt");
        Path unrelatedFile = tempDir.resolve("other/keep-me.txt");

        Files.createDirectories(activeFile.getParent());
        Files.createDirectories(unrelatedFile.getParent());
        Files.writeString(activeFile, "active");
        Files.writeString(deletedFile, "deleted");
        Files.writeString(recentOrphan, "recent orphan inside grace period");
        Files.writeString(oldOrphan, "old orphan past grace period");
        Files.writeString(unrelatedFile, "unrelated");

        FileTime threeHoursAgo = FileTime.from(Instant.now().minus(3, ChronoUnit.HOURS));
        Files.setLastModifiedTime(activeFile, threeHoursAgo);
        Files.setLastModifiedTime(oldOrphan, threeHoursAgo);

        UploadedDocumentRepository docRepo = mock(UploadedDocumentRepository.class);
        when(docRepo.findDeletedStorageKeys()).thenReturn(List.of("uploads/2026/12/deleted.txt"));
        when(docRepo.existsActiveByStorageKey("uploads/2026/12/deleted.txt")).thenReturn(false);
        when(docRepo.existsActiveByStorageKey("uploads/2026/12/active.txt")).thenReturn(true);
        when(docRepo.existsActiveByStorageKey("uploads/2026/12/old-orphan.txt")).thenReturn(false);

        StorageProperties props = new StorageProperties(tempDir.toString(), 60, 60, 3_600_000L);
        FileStorageService storageService = new LocalFileStorageService(props);
        StorageReconciliationService reconciliation = new StorageReconciliationService(docRepo, storageService, props);

        int removed = reconciliation.reconcileDeletedAndStaleFiles();
        assertThat(removed).isEqualTo(2);
        assertThat(Files.exists(deletedFile)).isFalse();
        assertThat(Files.exists(oldOrphan)).isFalse();
        assertThat(Files.exists(recentOrphan)).isTrue();
        assertThat(Files.exists(activeFile)).isTrue();
        assertThat(Files.exists(unrelatedFile)).isTrue();

        // When PostgreSQL fails, orphan sweep aborts without deleting remaining files
        Path protectedOrphan = tempDir.resolve("uploads/2026/12/protected-during-db-outage.txt");
        Files.writeString(protectedOrphan, "must survive db failure");
        Files.setLastModifiedTime(protectedOrphan, threeHoursAgo);
        when(docRepo.findDeletedStorageKeys()).thenThrow(new DataAccessResourceFailureException("DB down"));

        reconciliation.reconcileDeletedAndStaleFiles();
        assertThat(Files.exists(protectedOrphan)).isTrue();
    }

    @Test
    void runtimeStaleJobRecoveryPreservesActiveAndCompletedJobs() {
        ProcessingJobRepository jobRepo = mock(ProcessingJobRepository.class);
        UploadedDocumentRepository docRepo = mock(UploadedDocumentRepository.class);
        TextExtractionRepository extractionRepo = mock(TextExtractionRepository.class);
        AnalysisWorkerService workerService = mock(AnalysisWorkerService.class);
        AuditService auditService = mock(AuditService.class);

        ProcessingJobRecoveryRunner runner = new ProcessingJobRecoveryRunner(
                jobRepo,
                docRepo,
                extractionRepo,
                workerService,
                new AnalysisProperties(50, 50_000, 15, null, null, null),
                auditService
        );

        UUID staleProcessingId = UUID.randomUUID();
        UUID activeProcessingId = UUID.randomUUID();
        UUID validDocId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Instant now = Instant.now();

        ProcessingJobEntity staleProcessing = new ProcessingJobEntity(
                staleProcessingId, validDocId, userId, JobStatus.PROCESSING,
                null, null, now.minus(25, ChronoUnit.MINUTES), now.minus(20, ChronoUnit.MINUTES), null, null
        );
        ProcessingJobEntity activeProcessing = new ProcessingJobEntity(
                activeProcessingId, validDocId, userId, JobStatus.PROCESSING,
                null, null, now.minusSeconds(30), now.minusSeconds(20), null, null
        );

        when(jobRepo.findInFlightJobs()).thenReturn(List.of(staleProcessing, activeProcessing));
        when(jobRepo.markStaleProcessingJobFailed(eq(staleProcessingId), any(), any(), eq("ERR_STALE_JOB_EXPIRED"), any()))
                .thenReturn(true);
        when(jobRepo.markStaleProcessingJobFailed(eq(activeProcessingId), any(), any(), eq("ERR_STALE_JOB_EXPIRED"), any()))
                .thenReturn(false);

        ProcessingJobRecoveryRunner.RecoverySummary summary = runner.recoverStaleJobsPeriodically();
        assertThat(summary.failedInterrupted()).isEqualTo(1);
        verify(auditService).recordEvent(
                eq(userId), eq("ANONYMOUS"), eq("ANALYSIS_STALE_TIMEOUT"),
                eq("ProcessingJob"), eq(staleProcessingId), eq("FAILURE"), eq(null), any()
        );
        verify(auditService, never()).recordEvent(
                any(), any(), eq("ANALYSIS_STALE_TIMEOUT"),
                eq("ProcessingJob"), eq(activeProcessingId), any(), any(), any()
        );
    }

    @Test
    void retentionPurgeServicePurgesExpiredDocumentsAndDeletesPhysicalFilesPostCommit(@TempDir Path tempDir) throws Exception {
        UploadedDocumentRepository docRepo = mock(UploadedDocumentRepository.class);
        TextExtractionRepository extRepo = mock(TextExtractionRepository.class);
        PlagiarismResultRepository plagRepo = mock(PlagiarismResultRepository.class);
        AuditService auditService = mock(AuditService.class);
        FileStorageService storageService = new LocalFileStorageService(
                new StorageProperties(tempDir.toString(), 60, 60, 3_600_000L)
        );

        UUID docId = UUID.randomUUID();
        String storageKey = storageService.store(docId, "txt", "expired content".getBytes(), Instant.now());
        when(docRepo.findExpiredActiveDocuments(any()))
                .thenReturn(List.of(new UploadedDocumentRepository.ExpiredDocumentRef(docId, storageKey)));
        when(docRepo.softDelete(eq(docId), any())).thenReturn(true);

        PlatformTransactionManager txManager = new PlatformTransactionManager() {
            @Override
            public TransactionStatus getTransaction(TransactionDefinition definition) {
                if (!TransactionSynchronizationManager.isSynchronizationActive()) {
                    TransactionSynchronizationManager.initSynchronization();
                }
                return new SimpleTransactionStatus();
            }

            @Override
            public void commit(TransactionStatus status) {
                try {
                    TransactionSynchronizationManager.getSynchronizations()
                            .forEach(TransactionSynchronization::afterCommit);
                } finally {
                    if (TransactionSynchronizationManager.isSynchronizationActive()) {
                        TransactionSynchronizationManager.clearSynchronization();
                    }
                }
            }

            @Override
            public void rollback(TransactionStatus status) {
                if (TransactionSynchronizationManager.isSynchronizationActive()) {
                    TransactionSynchronizationManager.clearSynchronization();
                }
            }
        };

        RetentionPurgeService purgeService = new RetentionPurgeService(
                docRepo, extRepo, plagRepo, storageService, auditService, txManager
        );

        int purged = purgeService.purgeExpiredDocuments();
        assertThat(purged).isEqualTo(1);
        verify(extRepo).purgeExtractedTextByDocumentId(docId);
        verify(plagRepo).purgeMatchedExcerptsByDocumentId(docId);
        verify(auditService).recordEvent(
                eq(null), eq("ANONYMOUS"), eq("DOC_RETENTION_EXPIRED"),
                eq("UploadedDocument"), eq(docId), eq("SUCCESS"), eq(null), any()
        );
        assertThat(storageService.exists(storageKey)).isFalse();
    }
}

package com.veritextguard;

import com.veritextguard.config.AnalysisProperties;
import com.veritextguard.config.StorageProperties;
import com.veritextguard.config.UploadProperties;
import com.veritextguard.entity.AccountStatus;
import com.veritextguard.entity.CorpusSourceType;
import com.veritextguard.entity.DatasetProvenanceEntity;
import com.veritextguard.entity.ExtractionStatus;
import com.veritextguard.entity.JobStatus;
import com.veritextguard.entity.ProcessingJobEntity;
import com.veritextguard.entity.RoleName;
import com.veritextguard.entity.TextExtractionRecordEntity;
import com.veritextguard.entity.UploadedDocumentEntity;
import com.veritextguard.entity.UserEntity;
import com.veritextguard.entity.ValidationStatus;
import com.veritextguard.exception.ApiException;
import com.veritextguard.repository.AiAssessmentResultRepository;
import com.veritextguard.repository.CombinedReportRepository;
import com.veritextguard.repository.DatasetProvenanceRepository;
import com.veritextguard.repository.DocumentMetadataRepository;
import com.veritextguard.repository.PlagiarismResultRepository;
import com.veritextguard.repository.ProcessingJobRepository;
import com.veritextguard.repository.TextExtractionRepository;
import com.veritextguard.repository.UploadedDocumentRepository;
import com.veritextguard.repository.UserRepository;
import com.veritextguard.security.VeriTextUserPrincipal;
import com.veritextguard.service.AnalysisWorkerService;
import com.veritextguard.service.AuditService;
import com.veritextguard.service.DocumentAccessPolicy;
import com.veritextguard.service.DocumentService;
import com.veritextguard.service.FileStorageService;
import com.veritextguard.service.FileValidationService;
import com.veritextguard.service.LocalFileStorageService;
import com.veritextguard.service.TextExtractionService;
import com.veritextguard.service.detection.AiAssessmentEngine;
import com.veritextguard.service.detection.PlagiarismDetectionEngine;
import com.veritextguard.service.detection.StylometricAiAssessmentEngine;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DocumentServiceAndWorkerFailureTest {

    private static PlatformTransactionManager syncAwareTxManager() {
        return new PlatformTransactionManager() {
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
                            .forEach(s -> s.afterCompletion(org.springframework.transaction.support.TransactionSynchronization.STATUS_COMMITTED));
                } finally {
                    if (TransactionSynchronizationManager.isSynchronizationActive()) {
                        TransactionSynchronizationManager.clearSynchronization();
                    }
                }
            }

            @Override
            public void rollback(TransactionStatus status) {
                try {
                    TransactionSynchronizationManager.getSynchronizations()
                            .forEach(s -> s.afterCompletion(org.springframework.transaction.support.TransactionSynchronization.STATUS_ROLLED_BACK));
                } finally {
                    if (TransactionSynchronizationManager.isSynchronizationActive()) {
                        TransactionSynchronizationManager.clearSynchronization();
                    }
                }
            }
        };
    }

    @Test
    void cleansUpStoredFileWhenUploadTransactionRollsBackOnDuplicateConstraint(@TempDir Path tempDir) throws Exception {
        UploadedDocumentRepository docRepo = mock(UploadedDocumentRepository.class);
        DocumentMetadataRepository metaRepo = mock(DocumentMetadataRepository.class);
        TextExtractionRepository extRepo = mock(TextExtractionRepository.class);
        PlagiarismResultRepository plagRepo = mock(PlagiarismResultRepository.class);
        UserRepository userRepo = mock(UserRepository.class);
        AuditService auditService = mock(AuditService.class);

        UploadProperties uploadProps = new UploadProperties(10_485_760L, 255, 180);
        AnalysisProperties analysisProps = new AnalysisProperties(50, 50_000, 15, null, null, null);
        FileStorageService storageService = new LocalFileStorageService(
                new StorageProperties(tempDir.toString(), 60, 60, 3_600_000L)
        );

        DocumentService documentService = new DocumentService(
                docRepo,
                metaRepo,
                extRepo,
                plagRepo,
                userRepo,
                new FileValidationService(uploadProps),
                new TextExtractionService(analysisProps, uploadProps),
                storageService,
                new DocumentAccessPolicy(),
                auditService,
                uploadProps,
                syncAwareTxManager()
        );

        UUID userId = UUID.randomUUID();
        VeriTextUserPrincipal principal = new VeriTextUserPrincipal(new UserEntity(
                userId, "s@example.edu", "Student", "$2a$10$hash",
                UUID.randomUUID(), RoleName.ROLE_STUDENT, AccountStatus.ACTIVE, Instant.now(), Instant.now()
        ));

        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 55; i++) {
            sb.append("token").append(i).append(' ');
        }
        MockMultipartFile file = new MockMultipartFile(
                "file", "race.txt", "text/plain", sb.toString().getBytes(StandardCharsets.UTF_8)
        );

        when(docRepo.findActiveByOwnerAndSha256(eq(userId), any())).thenReturn(Optional.empty());
        when(docRepo.save(any())).thenThrow(new DataIntegrityViolationException("unique constraint"));

        assertThatThrownBy(() -> documentService.uploadDocument(principal, file, "Race Doc", null, null))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(api.getErrorCode()).isEqualTo("ERR_DUPLICATE_UPLOAD");
                });

        // Verify rollback synchronization cleaned up stored file
        try (var stream = Files.walk(tempDir)) {
            long fileCount = stream.filter(Files::isRegularFile).count();
            assertThat(fileCount).isZero();
        }
    }

    @Test
    void workerHandlesAtomicClaimDuplicateEmptyCorpusAndUnexpectedExceptions() {
        ProcessingJobRepository jobRepo = mock(ProcessingJobRepository.class);
        UploadedDocumentRepository docRepo = mock(UploadedDocumentRepository.class);
        TextExtractionRepository extRepo = mock(TextExtractionRepository.class);
        DatasetProvenanceRepository corpusRepo = mock(DatasetProvenanceRepository.class);
        PlagiarismResultRepository plagRepo = mock(PlagiarismResultRepository.class);
        AiAssessmentResultRepository aiRepo = mock(AiAssessmentResultRepository.class);
        CombinedReportRepository reportRepo = mock(CombinedReportRepository.class);
        PlagiarismDetectionEngine plagEngine = mock(PlagiarismDetectionEngine.class);
        AiAssessmentEngine aiEngine = new StylometricAiAssessmentEngine(
                new AnalysisProperties(50, 50_000, 15, null, null, null)
        );
        AuditService auditService = mock(AuditService.class);

        AnalysisWorkerService worker = new AnalysisWorkerService(
                jobRepo,
                docRepo,
                extRepo,
                corpusRepo,
                plagRepo,
                aiRepo,
                reportRepo,
                plagEngine,
                aiEngine,
                auditService,
                new ObjectMapper(),
                syncAwareTxManager()
        );

        UUID jobId = UUID.randomUUID();
        UUID docId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Instant now = Instant.now();

        // 1. Concurrent worker already claimed job -> immediate no-op
        when(jobRepo.claimPendingJob(eq(jobId), any())).thenReturn(false);
        worker.processJob(jobId);
        verify(docRepo, never()).findActiveById(any());

        // 2. Corpus becomes empty before worker scores -> job marked FAILED ERR_CORPUS_UNAVAILABLE
        when(jobRepo.claimPendingJob(eq(jobId), any())).thenReturn(true);
        when(jobRepo.findById(jobId)).thenReturn(Optional.of(new ProcessingJobEntity(
                jobId, docId, userId, JobStatus.PROCESSING, null, null, now, now, null, null
        )));
        when(docRepo.findActiveById(docId)).thenReturn(Optional.of(new UploadedDocumentEntity(
                docId, userId, null, "uploads/2026/12/x.txt", "a".repeat(64),
                ValidationStatus.VALIDATED, now.plusSeconds(3600), now, null
        )));
        when(extRepo.findByDocumentId(docId)).thenReturn(Optional.of(new TextExtractionRecordEntity(
                UUID.randomUUID(), docId, "Valid normalized body with enough text.", 60, 300,
                ExtractionStatus.SUCCESS, "utf8-plain-text", null, now
        )));
        when(corpusRepo.findAllEnabled()).thenReturn(List.of());

        worker.processJob(jobId);
        verify(jobRepo).markFailedFromActive(
                eq(jobId),
                eq("ERR_CORPUS_UNAVAILABLE"),
                any(),
                any(),
                any()
        );
        verify(reportRepo, never()).save(any());

        // 3. Unexpected runtime exception inside engine -> job marked FAILED ERR_ANALYSIS_PROCESSING_FAILED
        when(corpusRepo.findAllEnabled()).thenReturn(List.of(new DatasetProvenanceEntity(
                UUID.randomUUID(), "VTG-ORG-001", "Title", "cat",
                CorpusSourceType.SYNTHETIC, "Synthetic", "ref", "Reference corpus text body", true, null, now
        )));
        when(plagEngine.analyze(any(), any())).thenThrow(new IllegalStateException("Simulated engine crash"));

        worker.processJob(jobId);
        verify(jobRepo).markFailedFromActive(
                eq(jobId),
                eq("ERR_ANALYSIS_PROCESSING_FAILED"),
                any(),
                any(),
                any()
        );
    }
}

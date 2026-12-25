package com.veritextguard;

import com.veritextguard.config.ProcessingJobRecoveryRunner;
import com.veritextguard.config.RuntimeConfigService;
import com.veritextguard.config.SampleCorpusRunner;
import com.veritextguard.dto.CreateFeedbackRequest;
import com.veritextguard.dto.DocumentUploadResponse;
import com.veritextguard.dto.ProcessingJobResponse;
import com.veritextguard.dto.UpdateAdminConfigRequest;
import com.veritextguard.entity.AccountStatus;
import com.veritextguard.entity.FeedbackCategory;
import com.veritextguard.entity.JobStatus;
import com.veritextguard.entity.ProcessingJobEntity;
import com.veritextguard.entity.RoleEntity;
import com.veritextguard.entity.RoleName;
import com.veritextguard.entity.UserEntity;
import com.veritextguard.exception.ApiException;
import com.veritextguard.repository.ProcessingJobRepository;
import com.veritextguard.repository.RoleRepository;
import com.veritextguard.repository.UploadedDocumentRepository;
import com.veritextguard.repository.UserRepository;
import com.veritextguard.security.VeriTextUserPrincipal;
import com.veritextguard.service.AdminMetricsService;
import com.veritextguard.service.AnalysisOrchestrationService;
import com.veritextguard.service.DocumentService;
import com.veritextguard.service.FileStorageService;
import com.veritextguard.service.HistoryFeedbackService;
import com.veritextguard.service.PdfReportGeneratorService;
import com.veritextguard.service.ReportQueryService;
import com.veritextguard.service.RetentionPurgeService;
import com.veritextguard.service.StorageReconciliationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Live PostgreSQL integration verification.
 * Runs only when RUN_POSTGRES_IT=true and veritext_guard_dev is configured via environment variables.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "RUN_POSTGRES_IT", matches = "true")
class PostgresLiveIntegrationTest {

    @TempDir
    static Path tempStorageDir;

    @DynamicPropertySource
    static void overrideStorage(DynamicPropertyRegistry registry) {
        registry.add("app.storage.root-dir", () -> tempStorageDir.toString());
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private UploadedDocumentRepository uploadedDocumentRepository;
    @Autowired
    private FileStorageService fileStorageService;
    @Autowired
    private SampleCorpusRunner sampleCorpusRunner;
    @Autowired
    private DocumentService documentService;
    @Autowired
    private AnalysisOrchestrationService orchestrationService;
    @Autowired
    private ReportQueryService reportQueryService;
    @Autowired
    private RetentionPurgeService retentionPurgeService;
    @Autowired
    private StorageReconciliationService storageReconciliationService;
    @Autowired
    private ProcessingJobRecoveryRunner processingJobRecoveryRunner;
    @Autowired
    private ProcessingJobRepository processingJobRepository;
    @Autowired
    private HistoryFeedbackService historyFeedbackService;
    @Autowired
    private AdminMetricsService adminMetricsService;
    @Autowired
    private PdfReportGeneratorService pdfReportGeneratorService;
    @Autowired
    private RuntimeConfigService runtimeConfigService;

    @Test
    void databaseHas13TablesAndSeededRoles() {
        Integer tableCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public'",
                Integer.class
        );
        assertThat(tableCount).isEqualTo(13);

        Integer roleCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM roles", Integer.class);
        assertThat(roleCount).isEqualTo(3);
    }

    @Test
    void endToEndDocumentProcessingAndDeletePurgeAgainstLivePostgres() throws Exception {
        RoleEntity studentRole = roleRepository.findByRoleName(RoleName.ROLE_STUDENT).orElseThrow();
        RoleEntity adminRole = roleRepository.findByRoleName(RoleName.ROLE_ADMIN).orElseThrow();

        UUID testStudentId = UUID.randomUUID();
        UUID testAdminId = UUID.randomUUID();
        boolean createdTestAdmin = false;
        UUID createdDocId = null;

        try {
            if (userRepository.findFirstActiveAdminId().isEmpty()) {
                userRepository.save(new UserEntity(
                        testAdminId,
                        "it-admin-" + testAdminId + "@example.edu",
                        "IT Admin",
                        "$2a$10$dummyhashfortestingonly1234567890123456789012",
                        adminRole.roleId(),
                        RoleName.ROLE_ADMIN,
                        AccountStatus.ACTIVE,
                        Instant.now(),
                        Instant.now()
                ));
                createdTestAdmin = true;
            }

            UserEntity student = userRepository.save(new UserEntity(
                    testStudentId,
                    "it-student-" + testStudentId + "@example.edu",
                    "IT Student",
                    "$2a$10$dummyhashfortestingonly1234567890123456789012",
                    studentRole.roleId(),
                    RoleName.ROLE_STUDENT,
                    AccountStatus.ACTIVE,
                    Instant.now(),
                    Instant.now()
            ));
            VeriTextUserPrincipal studentPrincipal = new VeriTextUserPrincipal(student);

            SampleCorpusRunner.SeedSummary seedFirst = sampleCorpusRunner.seedSampleCorpus();
            assertThat(seedFirst.conflicts()).isEmpty();
            SampleCorpusRunner.SeedSummary seedSecond = sampleCorpusRunner.seedSampleCorpus();
            assertThat(seedSecond.insertedCount()).isZero();
            assertThat(seedSecond.conflicts()).isEmpty();

            byte[] sampleCopyBytes = Files.readAllBytes(
                    Path.of("..", "data", "sample", "plagiarism-copied", "vtg-cpy-001-supply-chain-direct-copy.txt")
            );
            MockMultipartFile multipartFile = new MockMultipartFile(
                    "file", "it-supply-chain-copy.txt", "text/plain", sampleCopyBytes
            );

            DocumentUploadResponse uploaded = documentService.uploadDocument(
                    studentPrincipal, multipartFile, "IT Supply Chain Essay", "IT-TEST", null
            );
            createdDocId = uploaded.documentId();

            String storageKey = uploadedDocumentRepository.findActiveById(createdDocId)
                    .orElseThrow()
                    .storageKey();
            assertThat(fileStorageService.exists(storageKey)).isTrue();

            assertThatThrownBy(() -> documentService.uploadDocument(
                    studentPrincipal, multipartFile, "Duplicate Attempt", "IT-TEST", null
            ))
                    .isInstanceOf(ApiException.class)
                    .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));

            ProcessingJobResponse queued = orchestrationService.initiateAnalysis(studentPrincipal, createdDocId, null);
            ProcessingJobResponse finalStatus = queued;
            for (int i = 0; i < 40; i++) {
                finalStatus = reportQueryService.getJobStatus(studentPrincipal, queued.jobId(), null);
                if (finalStatus.jobStatus() == JobStatus.COMPLETED || finalStatus.jobStatus() == JobStatus.FAILED) {
                    break;
                }
                Thread.sleep(50);
            }
            assertThat(finalStatus.jobStatus()).isEqualTo(JobStatus.COMPLETED);
            assertThat(finalStatus.reportId()).isNotNull();

            var report = reportQueryService.getCombinedReportById(studentPrincipal, finalStatus.reportId(), null);
            assertThat(report.plagiarismAssessment().matches()).isNotEmpty();
            assertThat(report.aiAssessment().signalBreakdown()).containsKey("sentenceLengthVariance");

            documentService.deleteDocument(studentPrincipal, createdDocId, null);
            assertThat(uploadedDocumentRepository.findActiveById(createdDocId)).isEmpty();
            assertThat(fileStorageService.exists(storageKey)).isFalse();

            String purgedText = jdbcTemplate.queryForObject(
                    "SELECT extracted_text FROM text_extraction_records WHERE document_id = ?",
                    String.class,
                    createdDocId
            );
            assertThat(purgedText).isNull();

            String purgedExcerpt = jdbcTemplate.queryForObject(
                    """
                    SELECT pm.matched_excerpt
                    FROM plagiarism_matches pm
                    INNER JOIN plagiarism_results pr ON pr.plagiarism_result_id = pm.plagiarism_result_id
                    INNER JOIN processing_jobs pj ON pj.job_id = pr.job_id
                    WHERE pj.document_id = ?
                    LIMIT 1
                    """,
                    String.class,
                    createdDocId
            );
            assertThat(purgedExcerpt).isEqualTo("[PURGED]");
        } finally {
            if (createdDocId != null) {
                jdbcTemplate.update("DELETE FROM processing_jobs WHERE document_id = ?", createdDocId);
                jdbcTemplate.update("DELETE FROM uploaded_documents WHERE document_id = ?", createdDocId);
            }
            jdbcTemplate.update("DELETE FROM audit_events WHERE actor_user_id IN (?, ?)", testStudentId, testAdminId);
            jdbcTemplate.update("DELETE FROM users WHERE user_id = ?", testStudentId);
            if (createdTestAdmin) {
                jdbcTemplate.update("UPDATE dataset_provenance SET added_by_user_id = NULL WHERE added_by_user_id = ?", testAdminId);
                jdbcTemplate.update("DELETE FROM users WHERE user_id = ?", testAdminId);
            }
        }
    }

    @Test
    void retentionPurgeOrphanReconciliationAndStaleJobRecoveryAgainstLivePostgres() throws Exception {
        RoleEntity studentRole = roleRepository.findByRoleName(RoleName.ROLE_STUDENT).orElseThrow();
        UUID testStudentId = UUID.randomUUID();
        UUID expiredDocId = null;
        UUID activeDocId = null;
        UUID staleJobId = UUID.randomUUID();
        UUID recentJobId = UUID.randomUUID();

        try {
            UserEntity student = userRepository.save(new UserEntity(
                    testStudentId,
                    "it-ret-" + testStudentId + "@example.edu",
                    "IT Retention Student",
                    "$2a$10$dummyhashfortestingonly1234567890123456789012",
                    studentRole.roleId(),
                    RoleName.ROLE_STUDENT,
                    AccountStatus.ACTIVE,
                    Instant.now(),
                    Instant.now()
            ));
            VeriTextUserPrincipal principal = new VeriTextUserPrincipal(student);

            StringBuilder sb1 = new StringBuilder();
            StringBuilder sb2 = new StringBuilder();
            for (int i = 1; i <= 55; i++) {
                sb1.append("retentionword").append(i).append(' ');
                sb2.append("activeword").append(i).append(' ');
            }

            DocumentUploadResponse expiredUpload = documentService.uploadDocument(
                    principal,
                    new MockMultipartFile("file", "expired.txt", "text/plain", sb1.toString().getBytes()),
                    "Expired Doc",
                    null,
                    null
            );
            expiredDocId = expiredUpload.documentId();
            String expiredStorageKey = uploadedDocumentRepository.findActiveById(expiredDocId).orElseThrow().storageKey();

            DocumentUploadResponse activeUpload = documentService.uploadDocument(
                    principal,
                    new MockMultipartFile("file", "active.txt", "text/plain", sb2.toString().getBytes()),
                    "Active Doc",
                    null,
                    null
            );
            activeDocId = activeUpload.documentId();
            String activeStorageKey = uploadedDocumentRepository.findActiveById(activeDocId).orElseThrow().storageKey();

            // 1. Retention purge: backdate expiredDoc retention_expires_at -> purged, activeDoc untouched
            jdbcTemplate.update(
                    "UPDATE uploaded_documents SET retention_expires_at = ? WHERE document_id = ?",
                    Timestamp.from(Instant.now().minus(2, ChronoUnit.HOURS)),
                    expiredDocId
            );
            int purged = retentionPurgeService.purgeExpiredDocuments();
            assertThat(purged).isGreaterThanOrEqualTo(1);
            assertThat(uploadedDocumentRepository.findActiveById(expiredDocId)).isEmpty();
            assertThat(fileStorageService.exists(expiredStorageKey)).isFalse();
            assertThat(uploadedDocumentRepository.findActiveById(activeDocId)).isPresent();
            assertThat(fileStorageService.exists(activeStorageKey)).isTrue();

            // 2. Crash-orphan reconciliation: recent file preserved, backdated orphan deleted
            Path orphanPath = tempStorageDir.resolve("uploads/2026/12/crash-orphan-it.txt");
            Files.createDirectories(orphanPath.getParent());
            Files.writeString(orphanPath, "uncommitted crash orphan");
            storageReconciliationService.reconcileDeletedAndStaleFiles();
            assertThat(Files.exists(orphanPath)).isTrue();

            Files.setLastModifiedTime(orphanPath, FileTime.from(Instant.now().minus(2, ChronoUnit.HOURS)));
            storageReconciliationService.reconcileDeletedAndStaleFiles();
            assertThat(Files.exists(orphanPath)).isFalse();
            assertThat(fileStorageService.exists(activeStorageKey)).isTrue();

            // 3. Runtime stale-job recovery: stale PROCESSING fails, recent PROCESSING remains untouched
            Instant now = Instant.now();
            processingJobRepository.save(new ProcessingJobEntity(
                    staleJobId, activeDocId, testStudentId, JobStatus.PROCESSING,
                    null, null, now.minus(35, ChronoUnit.MINUTES), now.minus(30, ChronoUnit.MINUTES), null, null
            ));
            processingJobRepository.save(new ProcessingJobEntity(
                    recentJobId, activeDocId, testStudentId, JobStatus.PROCESSING,
                    null, null, now.minusSeconds(20), now.minusSeconds(10), null, null
            ));

            processingJobRecoveryRunner.recoverStaleJobsPeriodically();
            assertThat(processingJobRepository.findById(staleJobId).orElseThrow().jobStatus())
                    .isEqualTo(JobStatus.FAILED);
            assertThat(processingJobRepository.findById(staleJobId).orElseThrow().failureCode())
                    .isEqualTo("ERR_STALE_JOB_EXPIRED");
            assertThat(processingJobRepository.findById(recentJobId).orElseThrow().jobStatus())
                    .isEqualTo(JobStatus.PROCESSING);
        } finally {
            jdbcTemplate.update("DELETE FROM processing_jobs WHERE job_id IN (?, ?)", staleJobId, recentJobId);
            if (expiredDocId != null) {
                jdbcTemplate.update("DELETE FROM audit_events WHERE target_entity_id = ?", expiredDocId);
                jdbcTemplate.update("DELETE FROM uploaded_documents WHERE document_id = ?", expiredDocId);
            }
            if (activeDocId != null) {
                jdbcTemplate.update("DELETE FROM audit_events WHERE target_entity_id = ?", activeDocId);
                jdbcTemplate.update("DELETE FROM uploaded_documents WHERE document_id = ?", activeDocId);
            }
            jdbcTemplate.update("DELETE FROM audit_events WHERE target_entity_id IN (?, ?) OR actor_user_id = ?",
                    staleJobId, recentJobId, testStudentId);
            jdbcTemplate.update("DELETE FROM users WHERE user_id = ?", testStudentId);
        }
    }

    @Test
    void historyDeduplicationFeedbackPdfMetricsReviewersAndRuntimeConfigAgainstLivePostgres() throws Exception {
        RoleEntity studentRole = roleRepository.findByRoleName(RoleName.ROLE_STUDENT).orElseThrow();
        RoleEntity facultyRole = roleRepository.findByRoleName(RoleName.ROLE_FACULTY).orElseThrow();
        RoleEntity adminRole = roleRepository.findByRoleName(RoleName.ROLE_ADMIN).orElseThrow();

        UUID student1Id = UUID.randomUUID();
        UUID student2Id = UUID.randomUUID();
        UUID activeFacultyId = UUID.randomUUID();
        UUID pendingFacultyId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        boolean createdTestAdmin = false;
        UUID doc1Id = null;
        UUID doc2Id = null;
        RuntimeConfigService.RuntimeConfigSnapshot originalConfig = runtimeConfigService.getSnapshot();

        try {
            if (userRepository.findFirstActiveAdminId().isEmpty()) {
                userRepository.save(new UserEntity(
                        adminId, "it-s8-admin-" + adminId + "@example.edu", "S8 Admin",
                        "$2a$10$dummyhashfortestingonly1234567890123456789012",
                        adminRole.roleId(), RoleName.ROLE_ADMIN, AccountStatus.ACTIVE, Instant.now(), Instant.now()
                ));
                createdTestAdmin = true;
            }
            sampleCorpusRunner.seedSampleCorpus();

            UserEntity s1 = userRepository.save(new UserEntity(
                    student1Id, "it-s8-s1-" + student1Id + "@example.edu", "S8 Student 1",
                    "$2a$10$dummyhashfortestingonly1234567890123456789012",
                    studentRole.roleId(), RoleName.ROLE_STUDENT, AccountStatus.ACTIVE, Instant.now(), Instant.now()
            ));
            UserEntity s2 = userRepository.save(new UserEntity(
                    student2Id, "it-s8-s2-" + student2Id + "@example.edu", "S8 Student 2",
                    "$2a$10$dummyhashfortestingonly1234567890123456789012",
                    studentRole.roleId(), RoleName.ROLE_STUDENT, AccountStatus.ACTIVE, Instant.now(), Instant.now()
            ));
            userRepository.save(new UserEntity(
                    activeFacultyId, "it-s8-fac-act-" + activeFacultyId + "@example.edu", "Active Prof",
                    "$2a$10$dummyhashfortestingonly1234567890123456789012",
                    facultyRole.roleId(), RoleName.ROLE_FACULTY, AccountStatus.ACTIVE, Instant.now(), Instant.now()
            ));
            userRepository.save(new UserEntity(
                    pendingFacultyId, "it-s8-fac-pen-" + pendingFacultyId + "@example.edu", "Pending Prof",
                    "$2a$10$dummyhashfortestingonly1234567890123456789012",
                    facultyRole.roleId(), RoleName.ROLE_FACULTY, AccountStatus.PENDING_APPROVAL, Instant.now(), Instant.now()
            ));

            VeriTextUserPrincipal s1Principal = new VeriTextUserPrincipal(s1);
            VeriTextUserPrincipal s2Principal = new VeriTextUserPrincipal(s2);

            // 1. Reviewer lookup returns ACTIVE faculty, never PENDING_APPROVAL
            var reviewers = userRepository.findActiveFacultyReviewers();
            assertThat(reviewers).anyMatch(r -> r.userId().equals(activeFacultyId));
            assertThat(reviewers).noneMatch(r -> r.userId().equals(pendingFacultyId));

            // 2. Upload doc1, run job1, insert an earlier failed job to ensure history returns 1 row (latest job)
            byte[] sampleCopyBytes = Files.readAllBytes(
                    Path.of("..", "data", "sample", "plagiarism-copied", "vtg-cpy-001-supply-chain-direct-copy.txt")
            );
            doc1Id = documentService.uploadDocument(
                    s1Principal,
                    new MockMultipartFile("file", "s8-copy.txt", "text/plain", sampleCopyBytes),
                    "S8 History Doc",
                    "CS-490",
                    null
            ).documentId();

            Instant originalDoc1Expiry = uploadedDocumentRepository.findActiveById(doc1Id).orElseThrow().retentionExpiresAt();

            // Older failed job on same document
            UUID oldFailedJobId = UUID.randomUUID();
            processingJobRepository.save(new ProcessingJobEntity(
                    oldFailedJobId, doc1Id, student1Id, JobStatus.FAILED,
                    "ERR_PREVIOUS", "Earlier failed run",
                    Instant.now().minusSeconds(120), Instant.now().minusSeconds(119),
                    Instant.now().minusSeconds(118), 1000L
            ));

            ProcessingJobResponse job2 = orchestrationService.initiateAnalysis(s1Principal, doc1Id, null);
            for (int i = 0; i < 40; i++) {
                job2 = reportQueryService.getJobStatus(s1Principal, job2.jobId(), null);
                if (job2.jobStatus() == JobStatus.COMPLETED || job2.jobStatus() == JobStatus.FAILED) {
                    break;
                }
                Thread.sleep(50);
            }
            assertThat(job2.jobStatus()).isEqualTo(JobStatus.COMPLETED);
            UUID reportId = job2.reportId();

            // History must contain exactly 1 row for doc1 showing latest COMPLETED job
            var historyPage = historyFeedbackService.getHistory(
                    s1Principal, null, null, null, null, 0, 20, null
            );
            assertThat(historyPage.content()).hasSize(1);
            assertThat(historyPage.content().get(0).documentId()).isEqualTo(doc1Id);
            assertThat(historyPage.content().get(0).jobStatus()).isEqualTo(JobStatus.COMPLETED);
            assertThat(historyPage.content().get(0).reportId()).isEqualTo(reportId);

            // 3. Feedback persistence + IDOR isolation
            historyFeedbackService.submitFeedback(
                    s1Principal, reportId,
                    new CreateFeedbackRequest(FeedbackCategory.HUMAN_REVIEW_NOTE, "Live DB review note"),
                    null
            );
            assertThat(historyFeedbackService.listFeedback(s1Principal, reportId, null))
                    .hasSize(1)
                    .allSatisfy(f -> assertThat(f.commentText()).isEqualTo("Live DB review note"));

            assertThatThrownBy(() -> historyFeedbackService.listFeedback(s2Principal, reportId, null))
                    .isInstanceOf(ApiException.class)
                    .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));

            // 4. PDF generation from live report
            var liveReport = reportQueryService.getCombinedReportById(s1Principal, reportId, null);
            byte[] pdfBytes = pdfReportGeneratorService.generateCombinedReportPdf(liveReport);
            assertThat(new String(pdfBytes, 0, 5)).isEqualTo("%PDF-");

            // 5. Admin aggregate metrics
            var metrics = adminMetricsService.getAggregateMetrics();
            assertThat(metrics.activeDocumentsCount()).isGreaterThanOrEqualTo(1L);
            assertThat(metrics.jobsByStatus()).containsKeys("PENDING", "PROCESSING", "COMPLETED", "FAILED");

            // 6. Retention config change applies only to NEW uploads; doc1 retention stays unchanged
            runtimeConfigService.updateConfig(
                    new UpdateAdminConfigRequest(5_242_880L, 50, 50_000, 30, 60, 15),
                    null,
                    null
            );
            assertThat(uploadedDocumentRepository.findActiveById(doc1Id).orElseThrow().retentionExpiresAt())
                    .isEqualTo(originalDoc1Expiry);

            byte[] otherContent = Files.readAllBytes(
                    Path.of("..", "data", "sample", "human-written", "vtg-hum-001-urban-heat-islands.txt")
            );
            doc2Id = documentService.uploadDocument(
                    s1Principal,
                    new MockMultipartFile("file", "s8-new-retention.txt", "text/plain", otherContent),
                    "New Retention Doc",
                    null,
                    null
            ).documentId();
            Instant doc2Expiry = uploadedDocumentRepository.findActiveById(doc2Id).orElseThrow().retentionExpiresAt();
            assertThat(doc2Expiry).isBefore(originalDoc1Expiry.minus(100, ChronoUnit.DAYS));
        } finally {
            runtimeConfigService.updateConfig(
                    new UpdateAdminConfigRequest(
                            originalConfig.maxUploadBytes(),
                            originalConfig.minWordCount(),
                            originalConfig.maxWordCount(),
                            originalConfig.retentionDays(),
                            originalConfig.orphanGraceMinutes(),
                            originalConfig.staleJobTimeoutMinutes()
                    ),
                    null,
                    null
            );
            if (doc1Id != null) {
                jdbcTemplate.update("DELETE FROM processing_jobs WHERE document_id = ?", doc1Id);
                jdbcTemplate.update("DELETE FROM uploaded_documents WHERE document_id = ?", doc1Id);
            }
            if (doc2Id != null) {
                jdbcTemplate.update("DELETE FROM processing_jobs WHERE document_id = ?", doc2Id);
                jdbcTemplate.update("DELETE FROM uploaded_documents WHERE document_id = ?", doc2Id);
            }
            jdbcTemplate.update("DELETE FROM audit_events WHERE actor_user_id IN (?, ?, ?, ?, ?)",
                    student1Id, student2Id, activeFacultyId, pendingFacultyId, adminId);
            jdbcTemplate.update("DELETE FROM users WHERE user_id IN (?, ?, ?, ?)",
                    student1Id, student2Id, activeFacultyId, pendingFacultyId);
            if (createdTestAdmin) {
                jdbcTemplate.update("UPDATE dataset_provenance SET added_by_user_id = NULL WHERE added_by_user_id = ?", adminId);
                jdbcTemplate.update("DELETE FROM users WHERE user_id = ?", adminId);
            }
        }
    }
}

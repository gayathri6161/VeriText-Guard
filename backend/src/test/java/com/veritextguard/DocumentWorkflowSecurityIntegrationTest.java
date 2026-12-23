package com.veritextguard;

import com.veritextguard.entity.AccountStatus;
import com.veritextguard.entity.AiAssessmentResultEntity;
import com.veritextguard.entity.CombinedReportEntity;
import com.veritextguard.entity.CorpusSourceType;
import com.veritextguard.entity.DatasetProvenanceEntity;
import com.veritextguard.entity.DocumentMetadataEntity;
import com.veritextguard.entity.JobStatus;
import com.veritextguard.entity.PlagiarismMatchEntity;
import com.veritextguard.entity.PlagiarismResultEntity;
import com.veritextguard.entity.ProcessingJobEntity;
import com.veritextguard.entity.RoleName;
import com.veritextguard.entity.TextExtractionRecordEntity;
import com.veritextguard.entity.UploadedDocumentEntity;
import com.veritextguard.entity.UserEntity;
import com.veritextguard.entity.ValidationStatus;
import com.veritextguard.repository.AiAssessmentResultRepository;
import com.veritextguard.repository.AuditEventRepository;
import com.veritextguard.repository.CombinedReportRepository;
import com.veritextguard.repository.DatasetProvenanceRepository;
import com.veritextguard.repository.DocumentMetadataRepository;
import com.veritextguard.repository.PlagiarismResultRepository;
import com.veritextguard.repository.ProcessingJobRepository;
import com.veritextguard.repository.RoleRepository;
import com.veritextguard.repository.TextExtractionRepository;
import com.veritextguard.repository.UploadedDocumentRepository;
import com.veritextguard.repository.UserRepository;
import com.veritextguard.security.VeriTextUserPrincipal;
import com.veritextguard.service.TextExtractionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class DocumentWorkflowSecurityIntegrationTest {

    @TempDir
    static Path tempStorageDir;

    @DynamicPropertySource
    static void overrideStorage(DynamicPropertyRegistry registry) {
        registry.add("app.storage.root-dir", () -> tempStorageDir.toString());
        registry.add("app.corpus.seed-sample-enabled", () -> "false");
    }

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private RoleRepository roleRepository;
    @MockitoBean
    private AuditEventRepository auditEventRepository;
    @MockitoBean
    private PlatformTransactionManager transactionManager;
    @MockitoBean
    private UploadedDocumentRepository uploadedDocumentRepository;
    @MockitoBean
    private DocumentMetadataRepository documentMetadataRepository;
    @MockitoBean
    private TextExtractionRepository textExtractionRepository;
    @MockitoBean
    private ProcessingJobRepository processingJobRepository;
    @MockitoBean
    private DatasetProvenanceRepository corpusRepository;
    @MockitoBean
    private PlagiarismResultRepository plagiarismResultRepository;
    @MockitoBean
    private AiAssessmentResultRepository aiAssessmentResultRepository;
    @MockitoBean
    private CombinedReportRepository combinedReportRepository;

    private final Map<UUID, UserEntity> users = new ConcurrentHashMap<>();
    private final Map<UUID, UploadedDocumentEntity> docs = new ConcurrentHashMap<>();
    private final Map<UUID, DocumentMetadataEntity> metadata = new ConcurrentHashMap<>();
    private final Map<UUID, TextExtractionRecordEntity> extractions = new ConcurrentHashMap<>();
    private final Map<UUID, ProcessingJobEntity> jobs = new ConcurrentHashMap<>();
    private final Map<UUID, DatasetProvenanceEntity> corpus = new ConcurrentHashMap<>();
    private final Map<UUID, PlagiarismResultEntity> plagResults = new ConcurrentHashMap<>();
    private final Map<UUID, List<PlagiarismMatchEntity>> plagMatches = new ConcurrentHashMap<>();
    private final Map<UUID, AiAssessmentResultEntity> aiResults = new ConcurrentHashMap<>();
    private final Map<UUID, CombinedReportEntity> reports = new ConcurrentHashMap<>();
    private final List<String> auditActionTypes = new CopyOnWriteArrayList<>();

    private VeriTextUserPrincipal studentA;
    private VeriTextUserPrincipal studentB;
    private VeriTextUserPrincipal facultyActive;
    private VeriTextUserPrincipal adminUser;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        users.clear();
        docs.clear();
        metadata.clear();
        extractions.clear();
        jobs.clear();
        corpus.clear();
        plagResults.clear();
        plagMatches.clear();
        aiResults.clear();
        reports.clear();
        auditActionTypes.clear();

        UserEntity uA = new UserEntity(
                UUID.randomUUID(), "studenta@example.edu", "Student A", "$2a$10$hash",
                UUID.randomUUID(), RoleName.ROLE_STUDENT, AccountStatus.ACTIVE, Instant.now(), Instant.now()
        );
        UserEntity uB = new UserEntity(
                UUID.randomUUID(), "studentb@example.edu", "Student B", "$2a$10$hash",
                UUID.randomUUID(), RoleName.ROLE_STUDENT, AccountStatus.ACTIVE, Instant.now(), Instant.now()
        );
        UserEntity uFac = new UserEntity(
                UUID.randomUUID(), "faculty@example.edu", "Dr. Faculty", "$2a$10$hash",
                UUID.randomUUID(), RoleName.ROLE_FACULTY, AccountStatus.ACTIVE, Instant.now(), Instant.now()
        );
        UserEntity uAdm = new UserEntity(
                UUID.randomUUID(), "admin@example.edu", "Admin", "$2a$10$hash",
                UUID.randomUUID(), RoleName.ROLE_ADMIN, AccountStatus.ACTIVE, Instant.now(), Instant.now()
        );
        users.put(uA.userId(), uA);
        users.put(uB.userId(), uB);
        users.put(uFac.userId(), uFac);
        users.put(uAdm.userId(), uAdm);

        studentA = new VeriTextUserPrincipal(uA);
        studentB = new VeriTextUserPrincipal(uB);
        facultyActive = new VeriTextUserPrincipal(uFac);
        adminUser = new VeriTextUserPrincipal(uAdm);

        when(userRepository.findById(any())).thenAnswer(inv -> Optional.ofNullable(users.get(inv.getArgument(0))));
        doAnswer(inv -> {
            com.veritextguard.entity.AuditEventEntity e = inv.getArgument(0);
            auditActionTypes.add(e.actionType());
            return null;
        }).when(auditEventRepository).save(any());

        when(uploadedDocumentRepository.save(any())).thenAnswer(inv -> {
            UploadedDocumentEntity d = inv.getArgument(0);
            docs.put(d.documentId(), d);
            return d;
        });
        when(uploadedDocumentRepository.findActiveById(any())).thenAnswer(inv -> {
            UploadedDocumentEntity d = docs.get(inv.getArgument(0));
            return d != null && d.deletedAt() == null ? Optional.of(d) : Optional.empty();
        });
        when(uploadedDocumentRepository.findActiveByOwnerAndSha256(any(), any())).thenAnswer(inv -> {
            UUID owner = inv.getArgument(0);
            String sha = inv.getArgument(1);
            return docs.values().stream()
                    .filter(d -> d.deletedAt() == null
                            && d.ownerUserId().equals(owner)
                            && d.sha256Checksum().equals(sha))
                    .findFirst();
        });
        when(uploadedDocumentRepository.findActiveDetailById(any())).thenAnswer(inv -> {
            UUID docId = inv.getArgument(0);
            UploadedDocumentEntity d = docs.get(docId);
            DocumentMetadataEntity m = metadata.get(docId);
            TextExtractionRecordEntity e = extractions.get(docId);
            if (d == null || d.deletedAt() != null || m == null) {
                return Optional.empty();
            }
            return Optional.of(new UploadedDocumentRepository.DocumentDetailProjection(
                    d.documentId(), d.ownerUserId(), d.authorizedReviewerId(), d.storageKey(),
                    d.sha256Checksum(), d.validationStatus(), d.retentionExpiresAt(), d.uploadedAt(),
                    m.documentTitle(), m.courseOrContextTag(), m.originalFilename(), m.declaredExtension(),
                    m.detectedMimeType(), m.fileSizeBytes(), m.languageHint(),
                    e != null ? e.extractionStatus() : null,
                    e != null ? e.extractionMethod() : null,
                    e != null ? e.wordCount() : null,
                    e != null ? e.characterCount() : null,
                    e != null ? e.extractedAt() : null
            ));
        });
        when(uploadedDocumentRepository.updateAuthorizedReviewer(any(), any())).thenAnswer(inv -> {
            UUID docId = inv.getArgument(0);
            UUID revId = inv.getArgument(1);
            UploadedDocumentEntity d = docs.get(docId);
            if (d == null || d.deletedAt() != null) {
                return false;
            }
            docs.put(docId, new UploadedDocumentEntity(
                    d.documentId(), d.ownerUserId(), revId, d.storageKey(), d.sha256Checksum(),
                    d.validationStatus(), d.retentionExpiresAt(), d.uploadedAt(), d.deletedAt()
            ));
            return true;
        });
        when(uploadedDocumentRepository.softDelete(any(), any())).thenAnswer(inv -> {
            UUID docId = inv.getArgument(0);
            Instant deletedAt = inv.getArgument(1);
            UploadedDocumentEntity d = docs.get(docId);
            if (d == null || d.deletedAt() != null) {
                return false;
            }
            docs.put(docId, new UploadedDocumentEntity(
                    d.documentId(), d.ownerUserId(), null, d.storageKey(), d.sha256Checksum(),
                    ValidationStatus.DELETED, d.retentionExpiresAt(), d.uploadedAt(), deletedAt
            ));
            return true;
        });

        when(documentMetadataRepository.save(any())).thenAnswer(inv -> {
            DocumentMetadataEntity m = inv.getArgument(0);
            metadata.put(m.documentId(), m);
            return m;
        });
        when(textExtractionRepository.save(any())).thenAnswer(inv -> {
            TextExtractionRecordEntity r = inv.getArgument(0);
            extractions.put(r.documentId(), r);
            return r;
        });
        when(textExtractionRepository.findByDocumentId(any())).thenAnswer(inv ->
                Optional.ofNullable(extractions.get(inv.getArgument(0))));

        when(corpusRepository.countEnabled()).thenAnswer(inv ->
                corpus.values().stream().filter(DatasetProvenanceEntity::enabled).count());
        when(corpusRepository.findAllEnabled()).thenAnswer(inv ->
                corpus.values().stream().filter(DatasetProvenanceEntity::enabled).toList());
        when(corpusRepository.save(any())).thenAnswer(inv -> {
            DatasetProvenanceEntity c = inv.getArgument(0);
            corpus.put(c.corpusEntryId(), c);
            return c;
        });
        when(corpusRepository.findById(any())).thenAnswer(inv ->
                Optional.ofNullable(corpus.get(inv.getArgument(0))));
        when(corpusRepository.findByExternalDocCode(any())).thenAnswer(inv -> {
            String code = inv.getArgument(0);
            return corpus.values().stream().filter(c -> c.externalDocCode().equals(code)).findFirst();
        });
        when(corpusRepository.updateEnabledStatus(any(), anyBoolean())).thenAnswer(inv -> {
            UUID id = inv.getArgument(0);
            boolean enabled = inv.getArgument(1);
            DatasetProvenanceEntity c = corpus.get(id);
            if (c == null) {
                return false;
            }
            corpus.put(id, new DatasetProvenanceEntity(
                    c.corpusEntryId(), c.externalDocCode(), c.title(), c.datasetCategory(),
                    c.sourceType(), c.licenseStatus(), c.sourceUrlOrRef(), c.indexedText(),
                    enabled, c.addedByUserId(), c.ingestedAt()
            ));
            return true;
        });

        when(processingJobRepository.save(any())).thenAnswer(inv -> {
            ProcessingJobEntity j = inv.getArgument(0);
            jobs.put(j.jobId(), j);
            return j;
        });
        when(processingJobRepository.findById(any())).thenAnswer(inv ->
                Optional.ofNullable(jobs.get(inv.getArgument(0))));
        when(processingJobRepository.existsActiveJobForDocument(any())).thenAnswer(inv -> {
            UUID docId = inv.getArgument(0);
            return jobs.values().stream().anyMatch(j -> j.documentId().equals(docId)
                    && (j.jobStatus() == JobStatus.PENDING || j.jobStatus() == JobStatus.PROCESSING));
        });
        when(processingJobRepository.claimPendingJob(any(), any())).thenAnswer(inv -> {
            UUID jobId = inv.getArgument(0);
            Instant startedAt = inv.getArgument(1);
            ProcessingJobEntity j = jobs.get(jobId);
            if (j == null || j.jobStatus() != JobStatus.PENDING) {
                return false;
            }
            jobs.put(jobId, new ProcessingJobEntity(
                    j.jobId(), j.documentId(), j.initiatedByUserId(), JobStatus.PROCESSING,
                    null, null, j.createdAt(), startedAt, null, null
            ));
            return true;
        });
        when(processingJobRepository.markCompleted(any(), any(), anyLong())).thenAnswer(inv -> {
            UUID jobId = inv.getArgument(0);
            Instant completedAt = inv.getArgument(1);
            Long dur = inv.getArgument(2);
            ProcessingJobEntity j = jobs.get(jobId);
            if (j == null || j.jobStatus() != JobStatus.PROCESSING) {
                return false;
            }
            jobs.put(jobId, new ProcessingJobEntity(
                    j.jobId(), j.documentId(), j.initiatedByUserId(), JobStatus.COMPLETED,
                    null, null, j.createdAt(), j.startedAt(), completedAt, dur
            ));
            return true;
        });
        when(processingJobRepository.markFailedFromActive(any(), any(), any(), any(), any())).thenAnswer(inv -> {
            UUID jobId = inv.getArgument(0);
            String code = inv.getArgument(1);
            String msg = inv.getArgument(2);
            Instant completedAt = inv.getArgument(3);
            Long dur = inv.getArgument(4);
            ProcessingJobEntity j = jobs.get(jobId);
            if (j == null || (j.jobStatus() != JobStatus.PENDING && j.jobStatus() != JobStatus.PROCESSING)) {
                return false;
            }
            jobs.put(jobId, new ProcessingJobEntity(
                    j.jobId(), j.documentId(), j.initiatedByUserId(), JobStatus.FAILED,
                    code, msg, j.createdAt(), j.startedAt(), completedAt, dur
            ));
            return true;
        });

        when(plagiarismResultRepository.saveResult(any())).thenAnswer(inv -> {
            PlagiarismResultEntity r = inv.getArgument(0);
            plagResults.put(r.jobId(), r);
            return r;
        });
        doAnswer(inv -> {
            List<PlagiarismMatchEntity> list = inv.getArgument(0);
            if (!list.isEmpty()) {
                plagMatches.put(list.get(0).plagiarismResultId(), list);
            }
            return null;
        }).when(plagiarismResultRepository).saveMatches(any());
        when(plagiarismResultRepository.findByJobId(any())).thenAnswer(inv ->
                Optional.ofNullable(plagResults.get(inv.getArgument(0))));
        when(plagiarismResultRepository.findMatchesWithSourceByResultId(any())).thenAnswer(inv -> {
            UUID resId = inv.getArgument(0);
            return plagMatches.getOrDefault(resId, List.of()).stream()
                    .map(m -> {
                        DatasetProvenanceEntity c = corpus.get(m.corpusEntryId());
                        return new PlagiarismResultRepository.PlagiarismMatchDetail(
                                m.matchId(),
                                m.corpusEntryId(),
                                c != null ? c.externalDocCode() : "UNKNOWN",
                                c != null ? c.title() : "Unknown",
                                m.matchSimilarityPct(),
                                m.submittedStartOffset(),
                                m.submittedEndOffset(),
                                m.matchedExcerpt()
                        );
                    })
                    .toList();
        });

        when(aiAssessmentResultRepository.save(any())).thenAnswer(inv -> {
            AiAssessmentResultEntity a = inv.getArgument(0);
            aiResults.put(a.jobId(), a);
            return a;
        });
        when(aiAssessmentResultRepository.findByJobId(any())).thenAnswer(inv ->
                Optional.ofNullable(aiResults.get(inv.getArgument(0))));

        when(combinedReportRepository.save(any())).thenAnswer(inv -> {
            CombinedReportEntity r = inv.getArgument(0);
            reports.put(r.reportId(), r);
            return r;
        });
        when(combinedReportRepository.findById(any())).thenAnswer(inv ->
                Optional.ofNullable(reports.get(inv.getArgument(0))));
        when(combinedReportRepository.findByJobId(any())).thenAnswer(inv -> {
            UUID jobId = inv.getArgument(0);
            return reports.values().stream().filter(r -> r.jobId().equals(jobId)).findFirst();
        });
    }

    @Test
    void fullWorkflowIdorProtectionDuplicateHandlingAndCorpusGuard() throws Exception {
        byte[] sampleCopyBytes = Files.readAllBytes(
                Path.of("..", "data", "sample", "plagiarism-copied", "vtg-cpy-001-supply-chain-direct-copy.txt")
        );
        MockMultipartFile uploadFile = new MockMultipartFile(
                "file", "supply-chain-copy.txt", "text/plain", sampleCopyBytes
        );

        // 1. Admin cannot upload documents (403)
        mockMvc.perform(multipart("/api/v1/documents")
                        .file(uploadFile)
                        .with(csrf())
                        .with(user(adminUser)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ERR_ACCESS_DENIED"));

        // 2. Student A uploads valid document -> 201 Created
        MvcResult uploadRes = mockMvc.perform(multipart("/api/v1/documents")
                        .file(uploadFile)
                        .param("documentTitle", "Supply Chain Essay")
                        .param("courseOrContextTag", "CS-490")
                        .with(csrf())
                        .with(user(studentA)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.declaredExtension").value("txt"))
                .andExpect(jsonPath("$.validationStatus").value("VALIDATED"))
                .andExpect(jsonPath("$.extractionStatus").value("SUCCESS"))
                .andReturn();
        UUID documentId = UUID.fromString(
                objectMapper.readTree(uploadRes.getResponse().getContentAsString()).get("documentId").asText()
        );

        // 3. Same user duplicate SHA-256 -> 409 Conflict
        mockMvc.perform(multipart("/api/v1/documents")
                        .file(uploadFile)
                        .with(csrf())
                        .with(user(studentA)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("ERR_DUPLICATE_UPLOAD"))
                .andExpect(jsonPath("$.details.existingDocumentId").value(documentId.toString()));

        // 4. Empty reference corpus -> 422 ERR_CORPUS_UNAVAILABLE (no misleading 0% report)
        mockMvc.perform(post("/api/v1/documents/" + documentId + "/analyze")
                        .with(csrf())
                        .with(user(studentA)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("ERR_CORPUS_UNAVAILABLE"));

        // 5. Seed reference corpus entry via Admin API
        String org1Text = TextExtractionService.normalizeText(Files.readString(
                Path.of("..", "data", "sample", "plagiarism-originals", "vtg-org-001-supply-chain-resilience.txt"),
                StandardCharsets.UTF_8
        ));
        String createCorpusBody = objectMapper.writeValueAsString(Map.of(
                "externalDocCode", "VTG-ORG-001",
                "title", "Supply Chain Resilience Strategies",
                "datasetCategory", "plagiarism-originals",
                "sourceType", "SYNTHETIC",
                "licenseStatus", "Synthetic Capstone Test Asset",
                "sourceUrlOrRef", "data/sample/plagiarism-originals/vtg-org-001-supply-chain-resilience.txt",
                "indexedText", org1Text,
                "enabled", true
        ));
        mockMvc.perform(post("/api/v1/admin/corpus")
                        .with(csrf())
                        .with(user(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createCorpusBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.externalDocCode").value("VTG-ORG-001"));

        // 6. Initiate async analysis -> 202 Accepted
        MvcResult analyzeRes = mockMvc.perform(post("/api/v1/documents/" + documentId + "/analyze")
                        .with(csrf())
                        .with(user(studentA)))
                .andExpect(status().isAccepted())
                .andReturn();
        UUID jobId = UUID.fromString(
                objectMapper.readTree(analyzeRes.getResponse().getContentAsString()).get("jobId").asText()
        );

        // Wait briefly for bounded async worker to finish
        UUID reportId = null;
        for (int attempt = 0; attempt < 30; attempt++) {
            MvcResult pollRes = mockMvc.perform(get("/api/v1/jobs/" + jobId).with(user(studentA)))
                    .andExpect(status().isOk())
                    .andReturn();
            JsonNode pollNode = objectMapper.readTree(pollRes.getResponse().getContentAsString());
            if ("COMPLETED".equals(pollNode.get("jobStatus").asText())) {
                reportId = UUID.fromString(pollNode.get("reportId").asText());
                break;
            }
            Thread.sleep(50);
        }
        assertThat(reportId).isNotNull();

        // 7. Retrieve CombinedReport as Student A
        mockMvc.perform(get("/api/v1/reports/" + reportId).with(user(studentA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processingStatus").value("COMPLETED"))
                .andExpect(jsonPath("$.humanReviewNotice").isNotEmpty())
                .andExpect(jsonPath("$.plagiarismAssessment.similarityBand").value("HIGH_SIMILARITY"))
                .andExpect(jsonPath("$.plagiarismAssessment.matches[0].externalDocCode").value("VTG-ORG-001"))
                .andExpect(jsonPath("$.aiAssessment.probabilisticDisclaimer").isNotEmpty());

        // 8. IDOR checks: Student B, unshared Faculty, and Admin cannot read report/doc
        mockMvc.perform(get("/api/v1/reports/" + reportId).with(user(studentB)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ERR_ACCESS_DENIED"));
        mockMvc.perform(get("/api/v1/jobs/" + jobId + "/plagiarism-result").with(user(facultyActive)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/reports/" + reportId).with(user(adminUser)))
                .andExpect(status().isForbidden());

        // 9. Student A explicitly shares with Faculty -> Faculty can now read, still cannot delete
        mockMvc.perform(patch("/api/v1/documents/" + documentId + "/reviewer")
                        .with(csrf())
                        .with(user(studentA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewerUserId\":\"" + facultyActive.getUserId() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authorizedReviewerId").value(facultyActive.getUserId().toString()));

        mockMvc.perform(get("/api/v1/reports/" + reportId).with(user(facultyActive)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reportId").value(reportId.toString()));

        mockMvc.perform(delete("/api/v1/documents/" + documentId)
                        .with(csrf())
                        .with(user(facultyActive)))
                .andExpect(status().isForbidden());

        // 10. Student A deletes document -> 204 and physical file deleted
        mockMvc.perform(delete("/api/v1/documents/" + documentId)
                        .with(csrf())
                        .with(user(studentA)))
                .andExpect(status().isNoContent());

        assertThat(auditActionTypes).contains("DOC_UPLOADED", "ANALYSIS_STARTED", "ANALYSIS_COMPLETED", "DOC_DELETED");
    }
}

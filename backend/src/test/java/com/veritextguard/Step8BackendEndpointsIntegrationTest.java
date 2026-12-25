package com.veritextguard;

import com.veritextguard.config.RuntimeConfigService;
import com.veritextguard.dto.AdminMetricsResponse;
import com.veritextguard.dto.FeedbackResponse;
import com.veritextguard.dto.HistoryItemResponse;
import com.veritextguard.dto.PagedResponse;
import com.veritextguard.entity.AccountStatus;
import com.veritextguard.entity.AiAssessmentResultEntity;
import com.veritextguard.entity.AuditEventEntity;
import com.veritextguard.entity.CombinedReportEntity;
import com.veritextguard.entity.FeedbackCategory;
import com.veritextguard.entity.JobStatus;
import com.veritextguard.entity.LikelihoodBand;
import com.veritextguard.entity.PlagiarismResultEntity;
import com.veritextguard.entity.ProcessingJobEntity;
import com.veritextguard.entity.ReportFormat;
import com.veritextguard.entity.RoleName;
import com.veritextguard.entity.SimilarityBand;
import com.veritextguard.entity.UploadedDocumentEntity;
import com.veritextguard.entity.UserEntity;
import com.veritextguard.entity.UserFeedbackEntity;
import com.veritextguard.entity.ValidationStatus;
import com.veritextguard.repository.AdminMetricsRepository;
import com.veritextguard.repository.AiAssessmentResultRepository;
import com.veritextguard.repository.AuditEventRepository;
import com.veritextguard.repository.CombinedReportRepository;
import com.veritextguard.repository.DatasetProvenanceRepository;
import com.veritextguard.repository.DocumentMetadataRepository;
import com.veritextguard.repository.HistoryRepository;
import com.veritextguard.repository.PlagiarismResultRepository;
import com.veritextguard.repository.ProcessingJobRepository;
import com.veritextguard.repository.RoleRepository;
import com.veritextguard.repository.TextExtractionRepository;
import com.veritextguard.repository.UploadedDocumentRepository;
import com.veritextguard.repository.UserFeedbackRepository;
import com.veritextguard.repository.UserRepository;
import com.veritextguard.security.VeriTextUserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class Step8BackendEndpointsIntegrationTest {

    @DynamicPropertySource
    static void disableSeed(DynamicPropertyRegistry registry) {
        registry.add("app.corpus.seed-sample-enabled", () -> "false");
    }

    @Autowired
    private WebApplicationContext context;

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
    @MockitoBean
    private HistoryRepository historyRepository;
    @MockitoBean
    private UserFeedbackRepository userFeedbackRepository;
    @MockitoBean
    private AdminMetricsRepository adminMetricsRepository;

    private VeriTextUserPrincipal studentOwner;
    private VeriTextUserPrincipal otherStudent;
    private VeriTextUserPrincipal sharedFaculty;
    private VeriTextUserPrincipal unsharedFaculty;
    private VeriTextUserPrincipal adminUser;

    private UUID reportId;
    private UUID jobId;
    private UUID docId;
    private final List<String> recordedAudits = new CopyOnWriteArrayList<>();
    private final List<FeedbackResponse> storedFeedback = new CopyOnWriteArrayList<>();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        recordedAudits.clear();
        storedFeedback.clear();

        UUID ownerId = UUID.randomUUID();
        UUID otherStudentId = UUID.randomUUID();
        UUID sharedFacultyId = UUID.randomUUID();
        UUID unsharedFacultyId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();

        studentOwner = principal(ownerId, "owner@example.edu", "Student Owner", RoleName.ROLE_STUDENT);
        otherStudent = principal(otherStudentId, "other@example.edu", "Other Student", RoleName.ROLE_STUDENT);
        sharedFaculty = principal(sharedFacultyId, "shared.prof@example.edu", "Shared Prof", RoleName.ROLE_FACULTY);
        unsharedFaculty = principal(unsharedFacultyId, "unshared.prof@example.edu", "Unshared Prof", RoleName.ROLE_FACULTY);
        adminUser = principal(adminId, "admin@example.edu", "Admin User", RoleName.ROLE_ADMIN);

        docId = UUID.randomUUID();
        jobId = UUID.randomUUID();
        reportId = UUID.randomUUID();
        UUID plagResultId = UUID.randomUUID();
        UUID aiResultId = UUID.randomUUID();
        Instant now = Instant.now();

        doAnswer(inv -> {
            AuditEventEntity ev = inv.getArgument(0);
            recordedAudits.add(ev.actionType());
            return null;
        }).when(auditEventRepository).save(any());

        when(combinedReportRepository.findById(reportId)).thenReturn(Optional.of(
                new CombinedReportEntity(
                        reportId, jobId, plagResultId, aiResultId, ReportFormat.JSON,
                        "Human review required.", null, now
                )
        ));
        when(processingJobRepository.findById(jobId)).thenReturn(Optional.of(
                new ProcessingJobEntity(jobId, docId, ownerId, JobStatus.COMPLETED, null, null, now, now, now, 120L)
        ));
        when(uploadedDocumentRepository.findActiveDetailById(docId)).thenReturn(Optional.of(
                new UploadedDocumentRepository.DocumentDetailProjection(
                        docId, ownerId, sharedFacultyId, "uploads/2026/12/doc.txt", "a".repeat(64),
                        ValidationStatus.VALIDATED, now.plusSeconds(86400), now,
                        "Capstone Essay", "CS-490", "essay.txt", "txt", "text/plain", 1500L, "en",
                        com.veritextguard.entity.ExtractionStatus.SUCCESS, "utf8-plain-text", 210, 1400, now
                )
        ));
        when(plagiarismResultRepository.findByJobId(jobId)).thenReturn(Optional.of(
                new PlagiarismResultEntity(
                        plagResultId, jobId, BigDecimal.valueOf(12.50), SimilarityBand.LOW_SIMILARITY,
                        4, "Corpus-bounded notice.", "ngram-tfidf-v1.0", now
                )
        ));
        when(plagiarismResultRepository.findMatchesWithSourceByResultId(plagResultId)).thenReturn(List.of());
        when(aiAssessmentResultRepository.findByJobId(jobId)).thenReturn(Optional.of(
                new AiAssessmentResultEntity(
                        aiResultId, jobId, BigDecimal.valueOf(40.00), LikelihoodBand.MODERATE_LIKELIHOOD,
                        "{\"sentenceLengthVariance\":5.1}", "Heuristic indicator disclaimer.", "stylometric-v1.0", now
                )
        ));

        when(userFeedbackRepository.save(any())).thenAnswer(inv -> {
            UserFeedbackEntity entity = inv.getArgument(0);
            storedFeedback.add(new FeedbackResponse(
                    entity.feedbackId(), entity.reportId(), entity.submittedByUserId(),
                    "Authorized User", entity.feedbackCategory(), entity.commentText(), entity.createdAt()
            ));
            return entity;
        });
        when(userFeedbackRepository.findByReportId(reportId)).thenAnswer(inv -> List.copyOf(storedFeedback));

        when(historyRepository.findHistory(any(), any(), any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PagedResponse<>(
                        List.of(new HistoryItemResponse(
                                docId, ownerId, sharedFacultyId, false, jobId, reportId,
                                "Capstone Essay", "CS-490", "txt",
                                ValidationStatus.VALIDATED, JobStatus.COMPLETED,
                                BigDecimal.valueOf(12.50), SimilarityBand.LOW_SIMILARITY,
                                BigDecimal.valueOf(40.00), LikelihoodBand.MODERATE_LIKELIHOOD,
                                now, now
                        )),
                        0, 20, 1L, 1
                ));

        when(userRepository.findActiveFacultyReviewers()).thenReturn(List.of(
                new UserRepository.ReviewerSummary(sharedFacultyId, "Shared Prof", "shared.prof@example.edu")
        ));

        when(adminMetricsRepository.collectAggregateMetrics()).thenReturn(new AdminMetricsResponse(
                10L, 6L, 2L, 1L, 15L, 4L, 4L,
                Map.of("PENDING", 1L, "PROCESSING", 0L, "COMPLETED", 12L, "FAILED", 2L)
        ));
    }

    private static VeriTextUserPrincipal principal(UUID id, String email, String name, RoleName role) {
        return new VeriTextUserPrincipal(new UserEntity(
                id, email, name, "$2a$10$hash", UUID.randomUUID(), role, AccountStatus.ACTIVE, Instant.now(), Instant.now()
        ));
    }

    @Test
    void pdfDownloadAndFeedbackEnforceReportLevelAuthorization() throws Exception {
        // Owner and shared faculty can download valid PDF
        MvcResult pdfRes = mockMvc.perform(get("/api/v1/reports/" + reportId + "/download").with(user(studentOwner)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"veritext-report-" + reportId + ".pdf\""))
                .andReturn();
        assertThat(new String(pdfRes.getResponse().getContentAsByteArray(), 0, 5)).isEqualTo("%PDF-");
        assertThat(recordedAudits).contains("REPORT_DOWNLOADED");

        mockMvc.perform(get("/api/v1/reports/" + reportId + "/download").with(user(sharedFaculty)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));

        // Unauthorized student, unshared faculty, and admin are blocked with 403
        mockMvc.perform(get("/api/v1/reports/" + reportId + "/download").with(user(otherStudent)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ERR_ACCESS_DENIED"));
        mockMvc.perform(get("/api/v1/reports/" + reportId + "/download").with(user(unsharedFaculty)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/reports/" + reportId + "/download").with(user(adminUser)))
                .andExpect(status().isForbidden());

        // Feedback submission & listing enforce report-level authorization
        mockMvc.perform(post("/api/v1/reports/" + reportId + "/feedback")
                        .with(csrf())
                        .with(user(sharedFaculty))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedbackCategory\":\"HUMAN_REVIEW_NOTE\",\"commentText\":\"Verified citations.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.feedbackCategory").value("HUMAN_REVIEW_NOTE"));

        mockMvc.perform(get("/api/v1/reports/" + reportId + "/feedback").with(user(studentOwner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].commentText").value("Verified citations."));

        mockMvc.perform(post("/api/v1/reports/" + reportId + "/feedback")
                        .with(csrf())
                        .with(user(otherStudent))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedbackCategory\":\"HELPFUL\",\"commentText\":\"Unauthorized\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/reports/" + reportId + "/feedback").with(user(unsharedFaculty)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/reports/" + reportId + "/feedback").with(user(adminUser)))
                .andExpect(status().isForbidden());
    }

    @Test
    void historyReviewersAdminConfigAndMetricsEnforceValidationAndRbac() throws Exception {
        // History pagination & date-range validation
        mockMvc.perform(get("/api/v1/history?page=-1&size=20").with(user(studentOwner)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION_FAILED"));
        mockMvc.perform(get("/api/v1/history?page=0&size=101").with(user(studentOwner)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/history?fromDate=2026-12-20T00:00:00Z&toDate=2026-12-10T00:00:00Z")
                        .with(user(studentOwner)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/history").with(user(studentOwner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].documentTitle").value("Capstone Essay"));

        mockMvc.perform(get("/api/v1/history").with(user(adminUser)))
                .andExpect(status().isForbidden());

        // Reviewer lookup strictly for Students
        mockMvc.perform(get("/api/v1/reviewers").with(user(studentOwner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("shared.prof@example.edu"));
        mockMvc.perform(get("/api/v1/reviewers").with(user(sharedFaculty)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/reviewers").with(user(adminUser)))
                .andExpect(status().isForbidden());

        // Admin metrics & config restricted to ROLE_ADMIN
        mockMvc.perform(get("/api/v1/admin/metrics").with(user(studentOwner)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/metrics").with(user(adminUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").value(10))
                .andExpect(jsonPath("$.jobsByStatus.COMPLETED").value(12));

        mockMvc.perform(get("/api/v1/admin/config").with(user(sharedFaculty)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/config").with(user(adminUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.persistenceMode").value(RuntimeConfigService.PERSISTENCE_MODE));

        // Rejects maxUploadBytes above multipart limit (15 MB)
        mockMvc.perform(put("/api/v1/admin/config")
                        .with(csrf())
                        .with(user(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "maxUploadBytes": 20971520,
                                  "minWordCount": 50,
                                  "maxWordCount": 50000,
                                  "retentionDays": 180,
                                  "orphanGraceMinutes": 60,
                                  "staleJobTimeoutMinutes": 15
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.maxUploadBytes").exists());

        mockMvc.perform(put("/api/v1/admin/config")
                        .with(csrf())
                        .with(user(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "maxUploadBytes": 5242880,
                                  "minWordCount": 55,
                                  "maxWordCount": 30000,
                                  "retentionDays": 120,
                                  "orphanGraceMinutes": 45,
                                  "staleJobTimeoutMinutes": 15
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.retentionDays").value(120));
    }
}

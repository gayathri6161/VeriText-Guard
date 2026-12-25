package com.veritextguard;

import com.veritextguard.config.AnalysisProperties;
import com.veritextguard.config.RuntimeConfigService;
import com.veritextguard.config.StorageProperties;
import com.veritextguard.config.UploadProperties;
import com.veritextguard.dto.AdminConfigResponse;
import com.veritextguard.dto.AiAssessmentResultResponse;
import com.veritextguard.dto.CombinedReportResponse;
import com.veritextguard.dto.PlagiarismMatchResponse;
import com.veritextguard.dto.PlagiarismResultResponse;
import com.veritextguard.dto.UpdateAdminConfigRequest;
import com.veritextguard.entity.AccountStatus;
import com.veritextguard.entity.JobStatus;
import com.veritextguard.entity.LikelihoodBand;
import com.veritextguard.entity.ReportFormat;
import com.veritextguard.entity.RoleName;
import com.veritextguard.entity.SimilarityBand;
import com.veritextguard.entity.UserEntity;
import com.veritextguard.exception.ApiException;
import com.veritextguard.security.VeriTextUserPrincipal;
import com.veritextguard.service.AuditService;
import com.veritextguard.service.PdfReportGeneratorService;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.util.unit.DataSize;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class PdfReportAndRuntimeConfigUnitTest {

    @Test
    void runtimeConfigValidatesMultipartBoundsCrossFieldLimitsAndAppliesAtomically() {
        AuditService auditService = mock(AuditService.class);
        RuntimeConfigService configService = new RuntimeConfigService(
                new UploadProperties(10_485_760L, 255, 180),
                new AnalysisProperties(50, 50_000, 15, null, null, null),
                new StorageProperties(null, 60, 60, 3_600_000L),
                auditService,
                DataSize.ofMegabytes(15)
        );

        VeriTextUserPrincipal admin = new VeriTextUserPrincipal(new UserEntity(
                UUID.randomUUID(), "admin@example.edu", "Admin", "$2a$10$hash",
                UUID.randomUUID(), RoleName.ROLE_ADMIN, AccountStatus.ACTIVE, Instant.now(), Instant.now()
        ));

        // 1. Rejects maxUploadBytes exceeding Spring multipart limit (15 MB)
        UpdateAdminConfigRequest overMultipart = new UpdateAdminConfigRequest(
                20L * 1024L * 1024L, 50, 50_000, 180, 60, 15
        );
        assertThatThrownBy(() -> configService.updateConfig(overMultipart, admin, null))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(api.getErrorCode()).isEqualTo("ERR_VALIDATION_FAILED");
                    assertThat(api.getDetails()).containsKey("maxUploadBytes");
                });

        // 2. Rejects minWordCount >= maxWordCount atomically without altering state
        UpdateAdminConfigRequest invalidWordBounds = new UpdateAdminConfigRequest(
                5_242_880L, 500, 500, 90, 30, 10
        );
        assertThatThrownBy(() -> configService.updateConfig(invalidWordBounds, admin, null))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getDetails()).containsKey("minWordCount"));

        assertThat(configService.getSnapshot().maxUploadBytes()).isEqualTo(10_485_760L);
        assertThat(configService.getSnapshot().retentionDays()).isEqualTo(180);

        // 3. Valid update swaps snapshot atomically and logs CONFIG_UPDATED
        AdminConfigResponse updated = configService.updateConfig(
                new UpdateAdminConfigRequest(5_242_880L, 60, 20_000, 90, 45, 20),
                admin,
                null
        );
        assertThat(updated.maxUploadBytes()).isEqualTo(5_242_880L);
        assertThat(updated.minWordCount()).isEqualTo(60);
        assertThat(updated.maxWordCount()).isEqualTo(20_000);
        assertThat(updated.retentionDays()).isEqualTo(90);
        assertThat(updated.persistenceMode()).isEqualTo(RuntimeConfigService.PERSISTENCE_MODE);
        verify(auditService).recordEvent(
                eq(admin.getUserId()), eq("ROLE_ADMIN"), eq("CONFIG_UPDATED"),
                eq("RuntimeConfig"), eq(null), eq("SUCCESS"), eq(null), any()
        );
    }

    @Test
    void pdfGeneratorSanitizesNonWinAnsiContentAndPaginatesLongReportsSafely() throws Exception {
        PdfReportGeneratorService generator = new PdfReportGeneratorService();
        UUID reportId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();
        UUID docId = UUID.randomUUID();

        List<PlagiarismMatchResponse> manyMatches = new ArrayList<>();
        for (int i = 1; i <= 18; i++) {
            manyMatches.add(new PlagiarismMatchResponse(
                    UUID.randomUUID(),
                    "VTG-ORG-00" + ((i % 4) + 1),
                    "Reference \u201CSource\u201D \u2014 Part " + i,
                    BigDecimal.valueOf(24.50),
                    i * 10,
                    i * 10 + 120,
                    "Matched excerpt with curly quotes \u2018test\u2019, line\nbreak, emoji \uD83D\uDE00, and non-latin \u4E2D\u6587 tokens."
            ));
        }

        CombinedReportResponse report = new CombinedReportResponse(
                reportId,
                jobId,
                JobStatus.COMPLETED,
                215L,
                Instant.now(),
                ReportFormat.JSON,
                "Human review is mandatory before any consequential academic decision.",
                new CombinedReportResponse.DocumentInfo(
                        docId,
                        "Research Draft \u2014 Ethics & AI \uD83D\uDCDD",
                        "CS-490",
                        "draft\tfile\u2026.txt",
                        "txt",
                        450,
                        3100,
                        "a".repeat(64),
                        Instant.now()
                ),
                new PlagiarismResultResponse(
                        UUID.randomUUID(),
                        jobId,
                        BigDecimal.valueOf(42.00),
                        SimilarityBand.MODERATE_SIMILARITY,
                        4,
                        "Similarity is computed strictly against VeriText Guard's managed reference corpus.",
                        "ngram-tfidf-v1.0",
                        manyMatches
                ),
                new AiAssessmentResultResponse(
                        UUID.randomUUID(),
                        jobId,
                        BigDecimal.valueOf(61.25),
                        LikelihoodBand.MODERATE_LIKELIHOOD,
                        Map.of("sentenceLengthVariance", 4.2, "lexicalDiversity", 0.58),
                        "AI-content assessment uses uncalibrated heuristic stylometric indicators and is NOT proof of authorship.",
                        "stylometric-v1.0"
                )
        );

        byte[] pdfBytes = generator.generateCombinedReportPdf(report);
        assertThat(pdfBytes).hasSizeGreaterThan(500);
        assertThat(new String(pdfBytes, 0, 5)).isEqualTo("%PDF-");

        try (PDDocument parsed = Loader.loadPDF(pdfBytes)) {
            assertThat(parsed.getNumberOfPages()).isGreaterThan(1);
            String extractedText = new PDFTextStripper().getText(parsed);
            assertThat(extractedText).contains("VERITEXT GUARD - COMBINED DOCUMENT ANALYSIS REPORT");
            assertThat(extractedText).contains("MANDATORY HUMAN REVIEW NOTICE");
            assertThat(extractedText).contains("VTG-ORG-001");
            assertThat(extractedText).contains("uncalibrated heuristic stylometric indicators");
        }
    }
}

package com.veritextguard.controller;

import com.veritextguard.dto.CombinedReportResponse;
import com.veritextguard.security.VeriTextUserPrincipal;
import com.veritextguard.service.AuditService;
import com.veritextguard.service.PdfReportGeneratorService;
import com.veritextguard.service.ReportQueryService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {

    private final ReportQueryService reportQueryService;
    private final PdfReportGeneratorService pdfReportGeneratorService;
    private final AuditService auditService;

    public ReportController(
            ReportQueryService reportQueryService,
            PdfReportGeneratorService pdfReportGeneratorService,
            AuditService auditService
    ) {
        this.reportQueryService = reportQueryService;
        this.pdfReportGeneratorService = pdfReportGeneratorService;
        this.auditService = auditService;
    }

    @GetMapping("/{reportId}")
    @PreAuthorize("hasAnyRole('STUDENT', 'FACULTY')")
    public ResponseEntity<CombinedReportResponse> getReportById(
            @AuthenticationPrincipal VeriTextUserPrincipal currentUser,
            @PathVariable UUID reportId,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(reportQueryService.getCombinedReportById(currentUser, reportId, request));
    }

    @GetMapping("/{reportId}/download")
    @PreAuthorize("hasAnyRole('STUDENT', 'FACULTY')")
    public ResponseEntity<byte[]> downloadReportPdf(
            @AuthenticationPrincipal VeriTextUserPrincipal currentUser,
            @PathVariable UUID reportId,
            HttpServletRequest request
    ) {
        CombinedReportResponse authorizedReport = reportQueryService.getCombinedReportById(currentUser, reportId, request);
        byte[] pdfBytes = pdfReportGeneratorService.generateCombinedReportPdf(authorizedReport);

        auditService.recordEvent(
                currentUser.getUserId(),
                currentUser.getRoleName().name(),
                "REPORT_DOWNLOADED",
                "CombinedReport",
                reportId,
                "SUCCESS",
                request,
                "Downloaded PDF combined report"
        );

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"veritext-report-" + reportId + ".pdf\"")
                .body(pdfBytes);
    }
}

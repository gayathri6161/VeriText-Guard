package com.veritextguard.controller;

import com.veritextguard.dto.CombinedReportResponse;
import com.veritextguard.security.VeriTextUserPrincipal;
import com.veritextguard.service.ReportQueryService;
import jakarta.servlet.http.HttpServletRequest;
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

    public ReportController(ReportQueryService reportQueryService) {
        this.reportQueryService = reportQueryService;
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
}

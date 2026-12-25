package com.veritextguard.controller;

import com.veritextguard.dto.CreateFeedbackRequest;
import com.veritextguard.dto.FeedbackResponse;
import com.veritextguard.dto.HistoryItemResponse;
import com.veritextguard.dto.PagedResponse;
import com.veritextguard.entity.JobStatus;
import com.veritextguard.security.VeriTextUserPrincipal;
import com.veritextguard.service.HistoryFeedbackService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class HistoryFeedbackController {

    private final HistoryFeedbackService historyFeedbackService;

    public HistoryFeedbackController(HistoryFeedbackService historyFeedbackService) {
        this.historyFeedbackService = historyFeedbackService;
    }

    @GetMapping("/history")
    @PreAuthorize("hasAnyRole('STUDENT', 'FACULTY')")
    public ResponseEntity<PagedResponse<HistoryItemResponse>> listHistory(
            @AuthenticationPrincipal VeriTextUserPrincipal currentUser,
            @RequestParam(required = false) JobStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(
                historyFeedbackService.getHistory(currentUser, status, search, fromDate, toDate, page, size, request)
        );
    }

    @PostMapping("/reports/{reportId}/feedback")
    @PreAuthorize("hasAnyRole('STUDENT', 'FACULTY')")
    public ResponseEntity<FeedbackResponse> submitFeedback(
            @AuthenticationPrincipal VeriTextUserPrincipal currentUser,
            @PathVariable UUID reportId,
            @Valid @RequestBody CreateFeedbackRequest requestDto,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(historyFeedbackService.submitFeedback(currentUser, reportId, requestDto, request));
    }

    @GetMapping("/reports/{reportId}/feedback")
    @PreAuthorize("hasAnyRole('STUDENT', 'FACULTY')")
    public ResponseEntity<List<FeedbackResponse>> listFeedback(
            @AuthenticationPrincipal VeriTextUserPrincipal currentUser,
            @PathVariable UUID reportId,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(historyFeedbackService.listFeedback(currentUser, reportId, request));
    }
}

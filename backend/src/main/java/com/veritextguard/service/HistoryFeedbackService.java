package com.veritextguard.service;

import com.veritextguard.dto.CreateFeedbackRequest;
import com.veritextguard.dto.FeedbackResponse;
import com.veritextguard.dto.HistoryItemResponse;
import com.veritextguard.dto.PagedResponse;
import com.veritextguard.entity.JobStatus;
import com.veritextguard.entity.RoleName;
import com.veritextguard.entity.UserFeedbackEntity;
import com.veritextguard.exception.ApiException;
import com.veritextguard.repository.HistoryRepository;
import com.veritextguard.repository.UserFeedbackRepository;
import com.veritextguard.security.VeriTextUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Provides role-scoped analysis history and report-level authorized feedback workflows.
 */
@Service
public class HistoryFeedbackService {

    private final HistoryRepository historyRepository;
    private final UserFeedbackRepository userFeedbackRepository;
    private final ReportQueryService reportQueryService;
    private final AuditService auditService;

    public HistoryFeedbackService(
            HistoryRepository historyRepository,
            UserFeedbackRepository userFeedbackRepository,
            ReportQueryService reportQueryService,
            AuditService auditService
    ) {
        this.historyRepository = historyRepository;
        this.userFeedbackRepository = userFeedbackRepository;
        this.reportQueryService = reportQueryService;
        this.auditService = auditService;
    }

    public PagedResponse<HistoryItemResponse> getHistory(
            VeriTextUserPrincipal currentUser,
            JobStatus statusFilter,
            String search,
            Instant fromDate,
            Instant toDate,
            int page,
            int size,
            HttpServletRequest request
    ) {
        if (currentUser.getRoleName() == RoleName.ROLE_ADMIN) {
            auditService.recordEvent(
                    currentUser.getUserId(),
                    currentUser.getRoleName().name(),
                    "HISTORY_READ_DENIED",
                    "UploadedDocument",
                    null,
                    "DENIED",
                    request,
                    "Administrator denied access to user document history"
            );
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ERR_ACCESS_DENIED",
                    "Administrators cannot browse private analysis history."
            );
        }

        Map<String, Object> errors = new LinkedHashMap<>();
        if (page < 0) {
            errors.put("page", "must be 0 or greater");
        }
        if (size < 1 || size > 100) {
            errors.put("size", "must be between 1 and 100");
        }
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            errors.put("fromDate", "must not be after toDate");
        }
        if (!errors.isEmpty()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_VALIDATION_FAILED",
                    "Invalid history query parameters.",
                    errors
            );
        }

        return historyRepository.findHistory(
                currentUser.getUserId(),
                currentUser.getRoleName(),
                statusFilter,
                search,
                fromDate,
                toDate,
                page,
                size
        );
    }

    public FeedbackResponse submitFeedback(
            VeriTextUserPrincipal currentUser,
            UUID reportId,
            CreateFeedbackRequest requestDto,
            HttpServletRequest request
    ) {
        // Enforces active non-deleted document, COMPLETED job, and DocumentAccessPolicy (IDOR defense).
        reportQueryService.getCombinedReportById(currentUser, reportId, request);

        String trimmedComment = StringUtils.hasText(requestDto.commentText())
                ? requestDto.commentText().trim()
                : null;

        Instant now = Instant.now();
        UUID feedbackId = UUID.randomUUID();
        UserFeedbackEntity entity = new UserFeedbackEntity(
                feedbackId,
                reportId,
                currentUser.getUserId(),
                requestDto.feedbackCategory(),
                trimmedComment,
                now
        );
        userFeedbackRepository.save(entity);

        auditService.recordEvent(
                currentUser.getUserId(),
                currentUser.getRoleName().name(),
                "FEEDBACK_SUBMITTED",
                "CombinedReport",
                reportId,
                "SUCCESS",
                request,
                "Submitted report feedback category=" + entity.feedbackCategory().name()
        );

        return new FeedbackResponse(
                feedbackId,
                reportId,
                currentUser.getUserId(),
                currentUser.getFullName(),
                entity.feedbackCategory(),
                trimmedComment,
                now
        );
    }

    public List<FeedbackResponse> listFeedback(
            VeriTextUserPrincipal currentUser,
            UUID reportId,
            HttpServletRequest request
    ) {
        reportQueryService.getCombinedReportById(currentUser, reportId, request);
        return userFeedbackRepository.findByReportId(reportId);
    }
}

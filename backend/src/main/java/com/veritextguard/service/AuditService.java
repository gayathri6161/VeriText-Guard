package com.veritextguard.service;

import com.veritextguard.dto.AuditEventResponse;
import com.veritextguard.dto.PagedResponse;
import com.veritextguard.entity.AuditEventEntity;
import com.veritextguard.repository.AuditEventRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Records append-only security and operational audit events without secrets or raw prose.
 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditEventRepository auditEventRepository;

    public AuditService(AuditEventRepository auditEventRepository) {
        this.auditEventRepository = auditEventRepository;
    }

    public void recordEvent(
            UUID actorUserId,
            String actorRole,
            String actionType,
            String targetEntityType,
            UUID targetEntityId,
            String outcome,
            HttpServletRequest request,
            String detailsSummary
    ) {
        String clientContext = buildClientContext(request);
        String safeSummary = detailsSummary != null && detailsSummary.length() > 500
                ? detailsSummary.substring(0, 500)
                : detailsSummary;

        AuditEventEntity entity = new AuditEventEntity(
                UUID.randomUUID(),
                Instant.now(),
                actorUserId,
                actorRole != null ? actorRole : "ANONYMOUS",
                actionType,
                targetEntityType,
                targetEntityId,
                outcome,
                clientContext,
                safeSummary
        );

        try {
            auditEventRepository.save(entity);
        } catch (DataAccessException ex) {
            log.warn("Unable to persist audit event actionType={} outcome={}", actionType, outcome);
        }
    }

    public PagedResponse<AuditEventResponse> getAuditLogs(
            String actionType,
            String outcome,
            UUID actorUserId,
            Instant fromDate,
            Instant toDate,
            int page,
            int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PagedResponse<AuditEventEntity> raw = auditEventRepository.findAuditEvents(
                actionType, outcome, actorUserId, fromDate, toDate, safePage, safeSize
        );
        List<AuditEventResponse> mapped = raw.content().stream()
                .map(e -> new AuditEventResponse(
                        e.auditEventId(),
                        e.occurredAt(),
                        e.actorUserId(),
                        e.actorRole(),
                        e.actionType(),
                        e.targetEntityType(),
                        e.targetEntityId(),
                        e.outcome(),
                        e.detailsSummary()
                ))
                .toList();
        return new PagedResponse<>(mapped, raw.page(), raw.size(), raw.totalElements(), raw.totalPages());
    }

    private String buildClientContext(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String remoteAddr = request.getRemoteAddr();
        if (remoteAddr == null) {
            return null;
        }
        return remoteAddr.length() > 128 ? remoteAddr.substring(0, 128) : remoteAddr;
    }
}

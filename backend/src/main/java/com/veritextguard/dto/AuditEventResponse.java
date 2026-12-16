package com.veritextguard.dto;

import java.time.Instant;
import java.util.UUID;

public record AuditEventResponse(
        UUID auditEventId,
        Instant occurredAt,
        UUID actorUserId,
        String actorRole,
        String actionType,
        String targetEntityType,
        UUID targetEntityId,
        String outcome,
        String detailsSummary
) {
}

package com.veritextguard.entity;

import java.time.Instant;
import java.util.UUID;

public record AuditEventEntity(
        UUID auditEventId,
        Instant occurredAt,
        UUID actorUserId,
        String actorRole,
        String actionType,
        String targetEntityType,
        UUID targetEntityId,
        String outcome,
        String clientContext,
        String detailsSummary
) {
}

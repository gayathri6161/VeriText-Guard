package com.veritextguard.repository;

import com.veritextguard.dto.PagedResponse;
import com.veritextguard.entity.AuditEventEntity;

import java.time.Instant;
import java.util.UUID;

public interface AuditEventRepository {

    void save(AuditEventEntity event);

    PagedResponse<AuditEventEntity> findAuditEvents(
            String actionType,
            String outcome,
            UUID actorUserId,
            Instant fromDate,
            Instant toDate,
            int page,
            int size
    );
}

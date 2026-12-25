package com.veritextguard.repository;

import com.veritextguard.dto.HistoryItemResponse;
import com.veritextguard.dto.PagedResponse;
import com.veritextguard.entity.JobStatus;
import com.veritextguard.entity.RoleName;

import java.time.Instant;
import java.util.UUID;

public interface HistoryRepository {

    PagedResponse<HistoryItemResponse> findHistory(
            UUID currentUserId,
            RoleName currentRole,
            JobStatus statusFilter,
            String search,
            Instant fromDate,
            Instant toDate,
            int page,
            int size
    );
}

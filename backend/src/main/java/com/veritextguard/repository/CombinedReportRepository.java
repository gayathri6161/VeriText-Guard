package com.veritextguard.repository;

import com.veritextguard.entity.CombinedReportEntity;

import java.util.Optional;
import java.util.UUID;

public interface CombinedReportRepository {

    CombinedReportEntity save(CombinedReportEntity report);

    Optional<CombinedReportEntity> findById(UUID reportId);

    Optional<CombinedReportEntity> findByJobId(UUID jobId);
}

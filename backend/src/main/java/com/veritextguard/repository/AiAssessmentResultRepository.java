package com.veritextguard.repository;

import com.veritextguard.entity.AiAssessmentResultEntity;

import java.util.Optional;
import java.util.UUID;

public interface AiAssessmentResultRepository {

    AiAssessmentResultEntity save(AiAssessmentResultEntity result);

    Optional<AiAssessmentResultEntity> findByJobId(UUID jobId);

    Optional<AiAssessmentResultEntity> findById(UUID aiResultId);
}

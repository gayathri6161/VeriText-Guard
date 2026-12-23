package com.veritextguard.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AiAssessmentResultEntity(
        UUID aiResultId,
        UUID jobId,
        BigDecimal aiLikelihoodScore,
        LikelihoodBand likelihoodBand,
        String signalBreakdownJson,
        String probabilisticDisclaimer,
        String modelVersion,
        Instant createdAt
) {
}

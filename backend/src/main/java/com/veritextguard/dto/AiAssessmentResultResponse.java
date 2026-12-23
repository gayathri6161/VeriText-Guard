package com.veritextguard.dto;

import com.veritextguard.entity.LikelihoodBand;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

public record AiAssessmentResultResponse(
        UUID aiResultId,
        UUID jobId,
        BigDecimal aiLikelihoodScore,
        LikelihoodBand likelihoodBand,
        Map<String, Object> signalBreakdown,
        String probabilisticDisclaimer,
        String modelVersion
) {
}

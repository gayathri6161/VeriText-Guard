package com.veritextguard.service.detection;

import com.veritextguard.entity.LikelihoodBand;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Replaceable boundary for heuristic AI-content assessment (WF-06, ASM-09).
 */
public interface AiAssessmentEngine {

    AiAssessmentComputation assess(String extractedText);

    record AiAssessmentComputation(
            BigDecimal aiLikelihoodScore,
            LikelihoodBand likelihoodBand,
            Map<String, Object> signalBreakdown,
            String probabilisticDisclaimer,
            String modelVersion
    ) {
    }
}

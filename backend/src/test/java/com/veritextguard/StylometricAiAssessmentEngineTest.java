package com.veritextguard;

import com.veritextguard.config.AnalysisProperties;
import com.veritextguard.service.TextExtractionService;
import com.veritextguard.service.detection.AiAssessmentEngine;
import com.veritextguard.service.detection.StylometricAiAssessmentEngine;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class StylometricAiAssessmentEngineTest {

    private final StylometricAiAssessmentEngine engine = new StylometricAiAssessmentEngine(
            new AnalysisProperties(50, 50_000, 15, null, null, null)
    );

    @Test
    void computesBoundedHeuristicSignalsAndMandatoryDisclaimer() throws Exception {
        String aiSample = TextExtractionService.normalizeText(Files.readString(
                Path.of("..", "data", "sample", "ai-generated", "vtg-aig-001-quantum-cryptography-overview.txt"),
                StandardCharsets.UTF_8
        ));

        AiAssessmentEngine.AiAssessmentComputation result = engine.assess(aiSample);

        assertThat(result.aiLikelihoodScore().doubleValue()).isBetween(0.0, 100.0);
        assertThat(result.likelihoodBand()).isNotNull();
        assertThat(result.modelVersion()).isEqualTo("stylometric-v1.0");
        assertThat(result.probabilisticDisclaimer())
                .contains("heuristic")
                .contains("NOT 100% accurate")
                .contains("Human review");
        assertThat(result.signalBreakdown())
                .containsKeys(
                        "assessmentBasis",
                        "sentenceCount",
                        "wordCount",
                        "sentenceLengthVariance",
                        "lexicalDiversity",
                        "ngramRepetitionIndex",
                        "punctuationUniformityIndex"
                );
        assertThat(result.signalBreakdown().get("assessmentBasis"))
                .isEqualTo("heuristic-stylometric-indicator-uncalibrated");
    }
}

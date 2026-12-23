package com.veritextguard.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configurable document-processing and detection parameters.
 *
 * <p>All numeric detection parameters (shingle size, band thresholds, and heuristic weights)
 * are provisional uncalibrated MVP defaults subject to empirical evaluation in later steps.
 */
@ConfigurationProperties(prefix = "app.analysis")
public record AnalysisProperties(
        int minWordCount,
        int maxWordCount,
        int staleJobTimeoutMinutes,
        Async async,
        Plagiarism plagiarism,
        AiHeuristic aiHeuristic
) {
    public AnalysisProperties {
        if (minWordCount <= 0) {
            minWordCount = 50;
        }
        if (maxWordCount <= minWordCount) {
            maxWordCount = 50_000;
        }
        if (staleJobTimeoutMinutes <= 0) {
            staleJobTimeoutMinutes = 15;
        }
        if (async == null) {
            async = new Async(2, 4, 32);
        }
        if (plagiarism == null) {
            plagiarism = new Plagiarism(5, 5, 0.70, 0.30, 1.00, 20.00, 50.00);
        }
        if (aiHeuristic == null) {
            aiHeuristic = new AiHeuristic(0.35, 0.30, 0.20, 0.15, 35.00, 70.00);
        }
    }

    public record Async(
            int corePoolSize,
            int maxPoolSize,
            int queueCapacity
    ) {
        public Async {
            if (corePoolSize <= 0) {
                corePoolSize = 2;
            }
            if (maxPoolSize < corePoolSize) {
                maxPoolSize = Math.max(4, corePoolSize);
            }
            if (queueCapacity <= 0) {
                queueCapacity = 32;
            }
        }
    }

    /**
     * Provisional uncalibrated plagiarism baseline settings.
     */
    public record Plagiarism(
            int shingleSize,
            int minMatchWords,
            double shingleWeight,
            double tfidfWeight,
            double lowThresholdPct,
            double moderateThresholdPct,
            double highThresholdPct
    ) {
        public Plagiarism {
            if (shingleSize < 2) {
                shingleSize = 5;
            }
            if (minMatchWords < shingleSize) {
                minMatchWords = shingleSize;
            }
            if (shingleWeight < 0.0 || tfidfWeight < 0.0 || (shingleWeight + tfidfWeight) <= 0.0) {
                shingleWeight = 0.70;
                tfidfWeight = 0.30;
            }
        }
    }

    /**
     * Provisional uncalibrated stylometric AI heuristic indicator settings.
     * These weights produce a heuristic indicator score and NOT a calibrated probability.
     */
    public record AiHeuristic(
            double weightSentenceVariance,
            double weightLexicalDiversity,
            double weightNgramRepetition,
            double weightPunctuationUniformity,
            double moderateThresholdScore,
            double elevatedThresholdScore
    ) {
        public AiHeuristic {
            double total = weightSentenceVariance + weightLexicalDiversity
                    + weightNgramRepetition + weightPunctuationUniformity;
            if (total <= 0.0) {
                weightSentenceVariance = 0.35;
                weightLexicalDiversity = 0.30;
                weightNgramRepetition = 0.20;
                weightPunctuationUniformity = 0.15;
            }
        }
    }
}

package com.veritextguard.service.detection;

import com.veritextguard.config.AnalysisProperties;
import com.veritextguard.entity.LikelihoodBand;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Transparent statistical/stylometric Java baseline for AI-content assessment (ASM-09).
 *
 * <p>IMPORTANT: Produces a heuristic stylometric indicator score — NOT a calibrated
 * probability and NOT proof of AI authorship. Feature weights and band thresholds from
 * {@link AnalysisProperties.AiHeuristic} are provisional uncalibrated MVP defaults.
 */
@Component
public class StylometricAiAssessmentEngine implements AiAssessmentEngine {

    public static final String MODEL_VERSION = "stylometric-v1.0";
    public static final String MANDATORY_DISCLAIMER =
            "AI-content assessment uses uncalibrated heuristic stylometric indicators and is NOT 100% accurate "
                    + "or proof of authorship. Short texts, technical prose, and non-native English writing may "
                    + "trigger false positives. Human review is required for any academic decision.";

    private static final Pattern SENTENCE_SPLIT = Pattern.compile("(?<=[.!?])\\s+|\\n+");
    private static final Pattern WORD_PATTERN = Pattern.compile("[\\p{L}\\p{N}]+(?:['’-][\\p{L}\\p{N}]+)*");

    private final AnalysisProperties analysisProperties;

    public StylometricAiAssessmentEngine(AnalysisProperties analysisProperties) {
        this.analysisProperties = analysisProperties;
    }

    @Override
    public AiAssessmentComputation assess(String extractedText) {
        List<String> words = extractWords(extractedText);
        List<Integer> sentenceWordCounts = extractSentenceWordCounts(extractedText);

        double sentenceLengthVariance = computeVariance(sentenceWordCounts);
        double sentenceUniformityIndicator = scoreSentenceUniformity(sentenceWordCounts, sentenceLengthVariance);

        double lexicalDiversity = computeLexicalDiversity(words);
        double lexicalUniformityIndicator = scoreLexicalDiversity(lexicalDiversity);

        double ngramRepetitionIndex = computeTrigramRepetition(words);
        double repetitionIndicator = Math.min(1.0, ngramRepetitionIndex / 0.25);

        double punctuationUniformity = computePunctuationUniformity(extractedText, sentenceWordCounts.size());

        AnalysisProperties.AiHeuristic cfg = analysisProperties.aiHeuristic();
        double weightSum = cfg.weightSentenceVariance()
                + cfg.weightLexicalDiversity()
                + cfg.weightNgramRepetition()
                + cfg.weightPunctuationUniformity();

        double weighted = ((cfg.weightSentenceVariance() * sentenceUniformityIndicator)
                + (cfg.weightLexicalDiversity() * lexicalUniformityIndicator)
                + (cfg.weightNgramRepetition() * repetitionIndicator)
                + (cfg.weightPunctuationUniformity() * punctuationUniformity)) / weightSum;

        double boundedScore = Math.max(0.0, Math.min(100.0, weighted * 100.0));
        BigDecimal score = BigDecimal.valueOf(boundedScore).setScale(2, RoundingMode.HALF_UP);
        LikelihoodBand band = classifyBand(score.doubleValue(), cfg);

        Map<String, Object> breakdown = new LinkedHashMap<>();
        breakdown.put("assessmentBasis", "heuristic-stylometric-indicator-uncalibrated");
        breakdown.put("sentenceCount", sentenceWordCounts.size());
        breakdown.put("wordCount", words.size());
        breakdown.put("sentenceLengthVariance", roundMetric(sentenceLengthVariance, 2));
        breakdown.put("lexicalDiversity", roundMetric(lexicalDiversity, 4));
        breakdown.put("ngramRepetitionIndex", roundMetric(ngramRepetitionIndex, 4));
        breakdown.put("punctuationUniformityIndex", roundMetric(punctuationUniformity, 4));

        return new AiAssessmentComputation(
                score,
                band,
                breakdown,
                MANDATORY_DISCLAIMER,
                MODEL_VERSION
        );
    }

    private static LikelihoodBand classifyBand(double score, AnalysisProperties.AiHeuristic cfg) {
        if (score < cfg.moderateThresholdScore()) {
            return LikelihoodBand.LOW_LIKELIHOOD;
        }
        if (score < cfg.elevatedThresholdScore()) {
            return LikelihoodBand.MODERATE_LIKELIHOOD;
        }
        return LikelihoodBand.ELEVATED_LIKELIHOOD;
    }

    private static List<String> extractWords(String text) {
        List<String> words = new ArrayList<>();
        if (text == null) {
            return words;
        }
        Matcher matcher = WORD_PATTERN.matcher(text);
        while (matcher.find()) {
            words.add(matcher.group().toLowerCase(Locale.ROOT));
        }
        return words;
    }

    private static List<Integer> extractSentenceWordCounts(String text) {
        List<Integer> counts = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return counts;
        }
        for (String sentence : SENTENCE_SPLIT.split(text.trim())) {
            int count = extractWords(sentence).size();
            if (count > 0) {
                counts.add(count);
            }
        }
        return counts;
    }

    private static double computeVariance(List<Integer> values) {
        if (values.size() < 2) {
            return 0.0;
        }
        double mean = values.stream().mapToInt(Integer::intValue).average().orElse(0.0);
        double sumSq = 0.0;
        for (int val : values) {
            double diff = val - mean;
            sumSq += diff * diff;
        }
        return sumSq / values.size();
    }

    private static double scoreSentenceUniformity(List<Integer> sentenceWordCounts, double variance) {
        if (sentenceWordCounts.size() < 2) {
            return 0.50;
        }
        double mean = sentenceWordCounts.stream().mapToInt(Integer::intValue).average().orElse(1.0);
        double cv = mean > 0.0 ? Math.sqrt(variance) / mean : 0.0;
        // Lower burstiness (coefficient of variation) maps higher on the heuristic indicator scale.
        return Math.max(0.0, Math.min(1.0, 1.0 - Math.min(1.0, cv / 0.75)));
    }

    private static double computeLexicalDiversity(List<String> words) {
        if (words.isEmpty()) {
            return 0.0;
        }
        Set<String> unique = new HashSet<>(words);
        return (double) unique.size() / words.size();
    }

    private static double scoreLexicalDiversity(double ttr) {
        // Very narrow or formulaically smoothed TTR bands tend toward higher stylometric regularity.
        if (ttr <= 0.0) {
            return 0.50;
        }
        double distanceFromMid = Math.abs(ttr - 0.55);
        return Math.max(0.0, Math.min(1.0, 1.0 - (distanceFromMid / 0.45)));
    }

    private static double computeTrigramRepetition(List<String> words) {
        if (words.size() < 3) {
            return 0.0;
        }
        int totalTrigrams = words.size() - 2;
        Map<String, Integer> freq = new HashMap<>();
        for (int i = 0; i <= words.size() - 3; i++) {
            String trigram = words.get(i) + " " + words.get(i + 1) + " " + words.get(i + 2);
            freq.merge(trigram, 1, Integer::sum);
        }
        int repeatedOccurrences = 0;
        for (int count : freq.values()) {
            if (count > 1) {
                repeatedOccurrences += (count - 1);
            }
        }
        return (double) repeatedOccurrences / totalTrigrams;
    }

    private static double computePunctuationUniformity(String text, int sentenceCount) {
        if (text == null || text.isEmpty() || sentenceCount <= 0) {
            return 0.50;
        }
        int commasAndSemicolons = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ',' || c == ';' || c == ':') {
                commasAndSemicolons++;
            }
        }
        double ratio = (double) commasAndSemicolons / sentenceCount;
        // Balanced ~1.0-2.0 clause markers per sentence reflects formulaic cadence
        double distance = Math.abs(ratio - 1.5);
        return Math.max(0.0, Math.min(1.0, 1.0 - Math.min(1.0, distance / 2.0)));
    }

    private static double roundMetric(double value, int scale) {
        return BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_UP).doubleValue();
    }
}

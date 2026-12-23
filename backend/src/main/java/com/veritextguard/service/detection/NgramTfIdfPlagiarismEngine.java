package com.veritextguard.service.detection;

import com.veritextguard.config.AnalysisProperties;
import com.veritextguard.entity.DatasetProvenanceEntity;
import com.veritextguard.entity.SimilarityBand;
import com.veritextguard.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic pure-Java lexical plagiarism engine combining k-word shingle matching
 * and TF-IDF cosine similarity strictly against enabled DatasetProvenance entries.
 *
 * <p>NOTE (Step 7): Shingle size, shingle/TF-IDF blend weights, and SimilarityBand thresholds
 * loaded from {@link AnalysisProperties.Plagiarism} are provisional uncalibrated MVP defaults
 * and do not constitute empirically calibrated precision/recall guarantees.
 */
@Component
public class NgramTfIdfPlagiarismEngine implements PlagiarismDetectionEngine {

    public static final String ALGORITHM_VERSION = "ngram-tfidf-v1.0";
    private static final Pattern TOKEN_PATTERN = Pattern.compile("[\\p{L}\\p{N}]+(?:['’-][\\p{L}\\p{N}]+)*");
    private static final int MAX_EXCERPT_LENGTH = 500;

    private final AnalysisProperties analysisProperties;

    public NgramTfIdfPlagiarismEngine(AnalysisProperties analysisProperties) {
        this.analysisProperties = analysisProperties;
    }

    @Override
    public PlagiarismComputation analyze(String extractedText, List<DatasetProvenanceEntity> enabledCorpus) {
        if (enabledCorpus == null || enabledCorpus.isEmpty()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_CORPUS_UNAVAILABLE",
                    "Plagiarism analysis cannot proceed because no enabled reference corpus documents are available."
            );
        }
        if (extractedText == null || extractedText.isBlank()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_NO_EXTRACTABLE_TEXT",
                    "Extracted document text is empty."
            );
        }

        AnalysisProperties.Plagiarism cfg = analysisProperties.plagiarism();
        List<TokenSpan> submittedTokens = tokenize(extractedText);
        if (submittedTokens.isEmpty()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_NO_EXTRACTABLE_TEXT",
                    "No searchable lexical tokens could be derived from the document."
            );
        }

        List<List<String>> corpusTokenLists = new ArrayList<>(enabledCorpus.size());
        for (DatasetProvenanceEntity entry : enabledCorpus) {
            corpusTokenLists.add(tokenize(entry.indexedText()).stream().map(TokenSpan::normalized).toList());
        }

        List<String> submittedWords = submittedTokens.stream().map(TokenSpan::normalized).toList();
        Map<String, Double> idf = computeIdf(submittedWords, corpusTokenLists);
        Map<String, Double> submittedVector = computeTfIdfVector(submittedWords, idf);

        Set<Integer> unionMatchedTokenIndices = new HashSet<>();
        double maxCosineSimilarity = 0.0;
        List<MatchedPassage> allMatches = new ArrayList<>();

        int effectiveShingleSize = Math.min(cfg.shingleSize(), submittedWords.size());

        for (int idx = 0; idx < enabledCorpus.size(); idx++) {
            DatasetProvenanceEntity corpusEntry = enabledCorpus.get(idx);
            List<String> corpusWords = corpusTokenLists.get(idx);
            if (corpusWords.isEmpty()) {
                continue;
            }

            int docShingleSize = Math.min(effectiveShingleSize, corpusWords.size());
            if (docShingleSize < 2) {
                continue;
            }

            Set<String> corpusShingles = buildShingleSet(corpusWords, docShingleSize);
            List<Integer> matchedPositions = new ArrayList<>();
            Set<Integer> docMatchedTokenIndices = new HashSet<>();

            for (int start = 0; start <= submittedWords.size() - docShingleSize; start++) {
                String shingle = joinTokens(submittedWords, start, docShingleSize);
                if (corpusShingles.contains(shingle)) {
                    matchedPositions.add(start);
                    for (int t = start; t < start + docShingleSize; t++) {
                        docMatchedTokenIndices.add(t);
                    }
                }
            }

            double cosineSimilarity = cosineSimilarity(submittedVector, computeTfIdfVector(corpusWords, idf));
            if (cosineSimilarity > maxCosineSimilarity) {
                maxCosineSimilarity = cosineSimilarity;
            }

            if (docMatchedTokenIndices.isEmpty()) {
                continue;
            }

            List<TokenRange> spans = mergeConsecutiveSpans(matchedPositions, docShingleSize);
            int minSpanTokens = Math.min(cfg.minMatchWords(), submittedWords.size());

            double docTokenCoverage = (double) docMatchedTokenIndices.size() / submittedWords.size();
            double docCombinedPct = clampPct(
                    blendScorePct(docTokenCoverage * 100.0, cosineSimilarity * 100.0, cfg)
            );

            boolean recordedSpanForEntry = false;
            for (TokenRange span : spans) {
                if ((span.endTokenExclusive() - span.startTokenInclusive()) < minSpanTokens) {
                    continue;
                }
                int charStart = submittedTokens.get(span.startTokenInclusive()).startOffset();
                int charEnd = submittedTokens.get(span.endTokenExclusive() - 1).endOffset();
                if (charEnd <= charStart) {
                    continue;
                }
                String excerpt = buildExcerpt(extractedText, charStart, charEnd);
                double spanSharePct = clampPct(
                        ((double) (span.endTokenExclusive() - span.startTokenInclusive()) / submittedWords.size()) * 100.0
                );
                BigDecimal matchPct = toRoundedDecimal(Math.max(spanSharePct, docCombinedPct));

                allMatches.add(new MatchedPassage(
                        corpusEntry.corpusEntryId(),
                        matchPct,
                        charStart,
                        charEnd,
                        excerpt
                ));
                for (int t = span.startTokenInclusive(); t < span.endTokenExclusive(); t++) {
                    unionMatchedTokenIndices.add(t);
                }
                recordedSpanForEntry = true;
            }

            if (!recordedSpanForEntry && docMatchedTokenIndices.size() >= minSpanTokens) {
                unionMatchedTokenIndices.addAll(docMatchedTokenIndices);
            }
        }

        double unionShingleCoveragePct = ((double) unionMatchedTokenIndices.size() / submittedWords.size()) * 100.0;
        double cosinePct = maxCosineSimilarity * 100.0;
        double overallPctRaw = unionMatchedTokenIndices.isEmpty()
                ? (cosinePct >= 15.0 ? cosinePct * cfg.tfidfWeight() : 0.0)
                : blendScorePct(unionShingleCoveragePct, cosinePct, cfg);

        BigDecimal overallPct = toRoundedDecimal(clampPct(overallPctRaw));
        SimilarityBand band = classifyBand(overallPct, !allMatches.isEmpty(), cfg);
        allMatches.sort(Comparator.comparingInt(MatchedPassage::submittedStartOffset));

        String scopeNotice = "Similarity is computed strictly against VeriText Guard's managed reference corpus ("
                + enabledCorpus.size()
                + " enabled document" + (enabledCorpus.size() == 1 ? "" : "s")
                + ") and does not represent an internet-wide search.";

        return new PlagiarismComputation(
                overallPct,
                band,
                enabledCorpus.size(),
                scopeNotice,
                ALGORITHM_VERSION,
                allMatches
        );
    }

    private static double blendScorePct(double shinglePct, double cosinePct, AnalysisProperties.Plagiarism cfg) {
        double weightSum = cfg.shingleWeight() + cfg.tfidfWeight();
        return ((cfg.shingleWeight() * shinglePct) + (cfg.tfidfWeight() * cosinePct)) / weightSum;
    }

    private static SimilarityBand classifyBand(
            BigDecimal overallPct,
            boolean hasMatches,
            AnalysisProperties.Plagiarism cfg
    ) {
        double score = overallPct.doubleValue();
        if (score <= 0.0 || (!hasMatches && score < cfg.lowThresholdPct())) {
            return SimilarityBand.NONE_DETECTED;
        }
        if (score < cfg.moderateThresholdPct()) {
            return SimilarityBand.LOW_SIMILARITY;
        }
        if (score < cfg.highThresholdPct()) {
            return SimilarityBand.MODERATE_SIMILARITY;
        }
        return SimilarityBand.HIGH_SIMILARITY;
    }

    private static List<TokenSpan> tokenize(String text) {
        List<TokenSpan> tokens = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return tokens;
        }
        Matcher matcher = TOKEN_PATTERN.matcher(text);
        while (matcher.find()) {
            String normalized = matcher.group().toLowerCase(Locale.ROOT);
            tokens.add(new TokenSpan(normalized, matcher.start(), matcher.end()));
        }
        return tokens;
    }

    private static Set<String> buildShingleSet(List<String> words, int shingleSize) {
        Set<String> set = new HashSet<>();
        for (int i = 0; i <= words.size() - shingleSize; i++) {
            set.add(joinTokens(words, i, shingleSize));
        }
        return set;
    }

    private static String joinTokens(List<String> words, int start, int length) {
        StringBuilder sb = new StringBuilder(length * 8);
        for (int i = 0; i < length; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(words.get(start + i));
        }
        return sb.toString();
    }

    private static List<TokenRange> mergeConsecutiveSpans(List<Integer> startPositions, int shingleSize) {
        List<TokenRange> merged = new ArrayList<>();
        if (startPositions.isEmpty()) {
            return merged;
        }
        int curStart = startPositions.get(0);
        int curEnd = curStart + shingleSize;
        for (int i = 1; i < startPositions.size(); i++) {
            int nextStart = startPositions.get(i);
            int nextEnd = nextStart + shingleSize;
            if (nextStart <= curEnd) {
                curEnd = Math.max(curEnd, nextEnd);
            } else {
                merged.add(new TokenRange(curStart, curEnd));
                curStart = nextStart;
                curEnd = nextEnd;
            }
        }
        merged.add(new TokenRange(curStart, curEnd));
        return merged;
    }

    private static Map<String, Double> computeIdf(List<String> submittedWords, List<List<String>> corpusDocs) {
        int totalDocs = 1 + corpusDocs.size();
        Map<String, Integer> docFreq = new HashMap<>();
        for (String term : new HashSet<>(submittedWords)) {
            docFreq.merge(term, 1, Integer::sum);
        }
        for (List<String> doc : corpusDocs) {
            for (String term : new HashSet<>(doc)) {
                docFreq.merge(term, 1, Integer::sum);
            }
        }
        Map<String, Double> idf = new HashMap<>(docFreq.size());
        for (Map.Entry<String, Integer> e : docFreq.entrySet()) {
            double val = Math.log((double) (totalDocs + 1) / (e.getValue() + 1)) + 1.0;
            idf.put(e.getKey(), val);
        }
        return idf;
    }

    private static Map<String, Double> computeTfIdfVector(List<String> words, Map<String, Double> idf) {
        if (words.isEmpty()) {
            return Map.of();
        }
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String word : words) {
            counts.merge(word, 1, Integer::sum);
        }
        double totalWords = words.size();
        Map<String, Double> vector = new HashMap<>(counts.size());
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            double tf = e.getValue() / totalWords;
            double weight = tf * idf.getOrDefault(e.getKey(), 1.0);
            vector.put(e.getKey(), weight);
        }
        return vector;
    }

    private static double cosineSimilarity(Map<String, Double> v1, Map<String, Double> v2) {
        if (v1.isEmpty() || v2.isEmpty()) {
            return 0.0;
        }
        double dot = 0.0;
        for (Map.Entry<String, Double> e : v1.entrySet()) {
            Double other = v2.get(e.getKey());
            if (other != null) {
                dot += e.getValue() * other;
            }
        }
        if (dot <= 0.0) {
            return 0.0;
        }
        double norm1 = 0.0;
        for (double val : v1.values()) {
            norm1 += val * val;
        }
        double norm2 = 0.0;
        for (double val : v2.values()) {
            norm2 += val * val;
        }
        double denom = Math.sqrt(norm1) * Math.sqrt(norm2);
        return denom == 0.0 ? 0.0 : Math.min(1.0, dot / denom);
    }

    private static String buildExcerpt(String fullText, int start, int end) {
        int safeEnd = Math.min(fullText.length(), Math.min(end, start + MAX_EXCERPT_LENGTH));
        String slice = fullText.substring(start, safeEnd).trim();
        if (safeEnd < end && slice.length() > 3) {
            slice = slice.substring(0, Math.min(slice.length(), MAX_EXCERPT_LENGTH - 3)).trim() + "...";
        }
        return slice.isEmpty() ? fullText.substring(start, Math.min(fullText.length(), start + 1)) : slice;
    }

    private static double clampPct(double val) {
        return Math.max(0.0, Math.min(100.0, val));
    }

    private static BigDecimal toRoundedDecimal(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    private record TokenSpan(String normalized, int startOffset, int endOffset) {
    }

    private record TokenRange(int startTokenInclusive, int endTokenExclusive) {
    }
}

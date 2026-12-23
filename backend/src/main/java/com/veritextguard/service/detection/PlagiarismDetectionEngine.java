package com.veritextguard.service.detection;

import com.veritextguard.entity.DatasetProvenanceEntity;
import com.veritextguard.entity.SimilarityBand;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Contract for corpus-bounded plagiarism similarity analysis (WF-05).
 */
public interface PlagiarismDetectionEngine {

    PlagiarismComputation analyze(String extractedText, List<DatasetProvenanceEntity> enabledCorpus);

    record PlagiarismComputation(
            BigDecimal overallSimilarityPct,
            SimilarityBand similarityBand,
            int corpusDocCount,
            String corpusScopeNotice,
            String algorithmVersion,
            List<MatchedPassage> matches
    ) {
    }

    record MatchedPassage(
            UUID corpusEntryId,
            BigDecimal matchSimilarityPct,
            int submittedStartOffset,
            int submittedEndOffset,
            String matchedExcerpt
    ) {
    }
}

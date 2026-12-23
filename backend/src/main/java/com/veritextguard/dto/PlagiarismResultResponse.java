package com.veritextguard.dto;

import com.veritextguard.entity.SimilarityBand;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record PlagiarismResultResponse(
        UUID plagiarismResultId,
        UUID jobId,
        BigDecimal overallSimilarityPct,
        SimilarityBand similarityBand,
        int corpusDocCount,
        String corpusScopeNotice,
        String algorithmVersion,
        List<PlagiarismMatchResponse> matches
) {
}

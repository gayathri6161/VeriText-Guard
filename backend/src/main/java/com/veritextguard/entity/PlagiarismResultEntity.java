package com.veritextguard.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PlagiarismResultEntity(
        UUID plagiarismResultId,
        UUID jobId,
        BigDecimal overallSimilarityPct,
        SimilarityBand similarityBand,
        int corpusDocCount,
        String corpusScopeNotice,
        String algorithmVersion,
        Instant createdAt
) {
}

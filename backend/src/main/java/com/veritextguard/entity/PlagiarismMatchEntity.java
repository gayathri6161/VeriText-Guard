package com.veritextguard.entity;

import java.math.BigDecimal;
import java.util.UUID;

public record PlagiarismMatchEntity(
        UUID matchId,
        UUID plagiarismResultId,
        UUID corpusEntryId,
        BigDecimal matchSimilarityPct,
        int submittedStartOffset,
        int submittedEndOffset,
        String matchedExcerpt
) {
}

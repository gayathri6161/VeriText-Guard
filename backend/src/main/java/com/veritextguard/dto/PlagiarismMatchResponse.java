package com.veritextguard.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record PlagiarismMatchResponse(
        UUID matchId,
        String externalDocCode,
        String sourceTitle,
        BigDecimal matchSimilarityPct,
        int submittedStartOffset,
        int submittedEndOffset,
        String matchedExcerpt
) {
}

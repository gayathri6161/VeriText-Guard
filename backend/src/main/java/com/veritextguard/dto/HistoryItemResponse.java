package com.veritextguard.dto;

import com.veritextguard.entity.JobStatus;
import com.veritextguard.entity.LikelihoodBand;
import com.veritextguard.entity.SimilarityBand;
import com.veritextguard.entity.ValidationStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record HistoryItemResponse(
        UUID documentId,
        UUID ownerUserId,
        UUID authorizedReviewerId,
        boolean sharedWithCurrentUser,
        UUID jobId,
        UUID reportId,
        String documentTitle,
        String courseOrContextTag,
        String declaredExtension,
        ValidationStatus validationStatus,
        JobStatus jobStatus,
        BigDecimal overallSimilarityPct,
        SimilarityBand similarityBand,
        BigDecimal aiLikelihoodScore,
        LikelihoodBand likelihoodBand,
        Instant uploadedAt,
        Instant analyzedAt
) {
}

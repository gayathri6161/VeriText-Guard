package com.veritextguard.dto;

import com.veritextguard.entity.FeedbackCategory;

import java.time.Instant;
import java.util.UUID;

public record FeedbackResponse(
        UUID feedbackId,
        UUID reportId,
        UUID submittedByUserId,
        String submittedByName,
        FeedbackCategory feedbackCategory,
        String commentText,
        Instant createdAt
) {
}

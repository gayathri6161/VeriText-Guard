package com.veritextguard.entity;

import java.time.Instant;
import java.util.UUID;

public record UserFeedbackEntity(
        UUID feedbackId,
        UUID reportId,
        UUID submittedByUserId,
        FeedbackCategory feedbackCategory,
        String commentText,
        Instant createdAt
) {
}

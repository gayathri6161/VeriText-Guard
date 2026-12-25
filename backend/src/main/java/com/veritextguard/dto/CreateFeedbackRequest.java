package com.veritextguard.dto;

import com.veritextguard.entity.FeedbackCategory;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateFeedbackRequest(
        @NotNull FeedbackCategory feedbackCategory,
        @Size(max = 2000) String commentText
) {
}

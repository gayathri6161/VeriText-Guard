package com.veritextguard.dto;

import java.util.UUID;

/**
 * Request to share (non-null active Faculty UUID) or revoke (null) reviewer access.
 */
public record ShareReviewerRequest(UUID reviewerUserId) {
}

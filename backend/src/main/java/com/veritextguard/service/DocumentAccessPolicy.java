package com.veritextguard.service;

import com.veritextguard.entity.RoleName;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Enforces Step 4/6 document ownership and Student/Faculty/Admin isolation rules.
 *
 * - ROLE_STUDENT: own uploaded documents only.
 * - ROLE_FACULTY: own uploaded documents OR explicitly shared documents.
 * - ROLE_ADMIN: metadata-scoped governance only; no raw document content access.
 */
@Component
public class DocumentAccessPolicy {

    public boolean canAccessDocumentContent(
            UUID currentUserId,
            RoleName currentRole,
            UUID documentOwnerId,
            UUID authorizedReviewerId
    ) {
        if (currentUserId == null || currentRole == null || documentOwnerId == null) {
            return false;
        }
        return switch (currentRole) {
            case ROLE_STUDENT -> documentOwnerId.equals(currentUserId);
            case ROLE_FACULTY -> documentOwnerId.equals(currentUserId)
                    || (authorizedReviewerId != null && authorizedReviewerId.equals(currentUserId));
            case ROLE_ADMIN -> false;
        };
    }

    public boolean canShareDocumentWithReviewer(
            UUID currentUserId,
            RoleName currentRole,
            UUID documentOwnerId
    ) {
        return currentUserId != null
                && currentRole == RoleName.ROLE_STUDENT
                && currentUserId.equals(documentOwnerId);
    }
}

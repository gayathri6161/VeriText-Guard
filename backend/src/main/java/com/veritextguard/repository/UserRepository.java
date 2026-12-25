package com.veritextguard.repository;

import com.veritextguard.dto.PagedResponse;
import com.veritextguard.entity.AccountStatus;
import com.veritextguard.entity.RoleName;
import com.veritextguard.entity.UserEntity;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository {

    Optional<UserEntity> findByEmail(String normalizedEmail);

    Optional<UserEntity> findById(UUID userId);

    boolean existsByEmail(String normalizedEmail);

    UserEntity save(UserEntity user);

    PagedResponse<UserEntity> findUsers(
            RoleName roleFilter,
            AccountStatus statusFilter,
            String search,
            int page,
            int size
    );

    void updateStatus(UUID userId, AccountStatus status, Instant updatedAt);

    void updateRole(UUID userId, UUID roleId, Instant updatedAt);

    long countActiveAdmins();

    Optional<UUID> findFirstActiveAdminId();

    List<ReviewerSummary> findActiveFacultyReviewers();

    record ReviewerSummary(UUID userId, String fullName, String email) {
    }
}

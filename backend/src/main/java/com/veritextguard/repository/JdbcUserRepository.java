package com.veritextguard.repository;

import com.veritextguard.dto.PagedResponse;
import com.veritextguard.entity.AccountStatus;
import com.veritextguard.entity.RoleName;
import com.veritextguard.entity.UserEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcUserRepository implements UserRepository {

    private static final RowMapper<UserEntity> USER_ROW_MAPPER = (rs, rowNum) -> new UserEntity(
            rs.getObject("user_id", UUID.class),
            rs.getString("email"),
            rs.getString("full_name"),
            rs.getString("password_hash"),
            rs.getObject("role_id", UUID.class),
            RoleName.valueOf(rs.getString("role_name")),
            AccountStatus.valueOf(rs.getString("account_status")),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant()
    );

    private static final String BASE_SELECT = """
            SELECT u.user_id, u.email, u.full_name, u.password_hash, u.role_id,
                   r.role_name, u.account_status, u.created_at, u.updated_at
            FROM users u
            INNER JOIN roles r ON r.role_id = u.role_id
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public JdbcUserRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<UserEntity> findByEmail(String normalizedEmail) {
        String sql = BASE_SELECT + " WHERE LOWER(u.email) = :email";
        MapSqlParameterSource params = new MapSqlParameterSource("email", normalizedEmail);
        return jdbcTemplate.query(sql, params, USER_ROW_MAPPER).stream().findFirst();
    }

    @Override
    public Optional<UserEntity> findById(UUID userId) {
        String sql = BASE_SELECT + " WHERE u.user_id = :userId";
        MapSqlParameterSource params = new MapSqlParameterSource("userId", userId);
        return jdbcTemplate.query(sql, params, USER_ROW_MAPPER).stream().findFirst();
    }

    @Override
    public boolean existsByEmail(String normalizedEmail) {
        String sql = "SELECT COUNT(*) FROM users WHERE LOWER(email) = :email";
        Long count = jdbcTemplate.queryForObject(
                sql,
                new MapSqlParameterSource("email", normalizedEmail),
                Long.class
        );
        return count != null && count > 0;
    }

    @Override
    public UserEntity save(UserEntity user) {
        String sql = """
                INSERT INTO users (
                    user_id, email, full_name, password_hash, role_id,
                    account_status, created_at, updated_at
                )
                VALUES (
                    :userId, :email, :fullName, :passwordHash, :roleId,
                    :accountStatus, :createdAt, :updatedAt
                )
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("userId", user.userId())
                .addValue("email", user.email())
                .addValue("fullName", user.fullName())
                .addValue("passwordHash", user.passwordHash())
                .addValue("roleId", user.roleId())
                .addValue("accountStatus", user.accountStatus().name())
                .addValue("createdAt", Timestamp.from(user.createdAt()))
                .addValue("updatedAt", Timestamp.from(user.updatedAt()));
        jdbcTemplate.update(sql, params);
        return user;
    }

    @Override
    public PagedResponse<UserEntity> findUsers(
            RoleName roleFilter,
            AccountStatus statusFilter,
            String search,
            int page,
            int size
    ) {
        List<String> predicates = new ArrayList<>();
        MapSqlParameterSource params = new MapSqlParameterSource();

        if (roleFilter != null) {
            predicates.add("r.role_name = :roleName");
            params.addValue("roleName", roleFilter.name());
        }
        if (statusFilter != null) {
            predicates.add("u.account_status = :accountStatus");
            params.addValue("accountStatus", statusFilter.name());
        }
        if (StringUtils.hasText(search)) {
            predicates.add("(LOWER(u.email) LIKE :search OR LOWER(u.full_name) LIKE :search)");
            params.addValue("search", "%" + search.trim().toLowerCase() + "%");
        }

        String whereClause = predicates.isEmpty() ? "" : " WHERE " + String.join(" AND ", predicates);

        String countSql = "SELECT COUNT(*) FROM users u INNER JOIN roles r ON r.role_id = u.role_id" + whereClause;
        Long totalElementsObj = jdbcTemplate.queryForObject(countSql, params, Long.class);
        long totalElements = totalElementsObj != null ? totalElementsObj : 0L;

        params.addValue("limit", size);
        params.addValue("offset", (long) page * size);

        String dataSql = BASE_SELECT + whereClause + " ORDER BY u.created_at DESC LIMIT :limit OFFSET :offset";
        List<UserEntity> content = jdbcTemplate.query(dataSql, params, USER_ROW_MAPPER);
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);

        return new PagedResponse<>(content, page, size, totalElements, totalPages);
    }

    @Override
    public void updateStatus(UUID userId, AccountStatus status, Instant updatedAt) {
        String sql = "UPDATE users SET account_status = :status, updated_at = :updatedAt WHERE user_id = :userId";
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("status", status.name())
                .addValue("updatedAt", Timestamp.from(updatedAt))
                .addValue("userId", userId);
        jdbcTemplate.update(sql, params);
    }

    @Override
    public void updateRole(UUID userId, UUID roleId, Instant updatedAt) {
        String sql = "UPDATE users SET role_id = :roleId, updated_at = :updatedAt WHERE user_id = :userId";
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("roleId", roleId)
                .addValue("updatedAt", Timestamp.from(updatedAt))
                .addValue("userId", userId);
        jdbcTemplate.update(sql, params);
    }

    @Override
    public long countActiveAdmins() {
        String sql = """
                SELECT COUNT(*)
                FROM users u
                INNER JOIN roles r ON r.role_id = u.role_id
                WHERE r.role_name = 'ROLE_ADMIN' AND u.account_status = 'ACTIVE'
                """;
        Long count = jdbcTemplate.queryForObject(sql, new MapSqlParameterSource(), Long.class);
        return count != null ? count : 0L;
    }

    @Override
    public Optional<UUID> findFirstActiveAdminId() {
        String sql = """
                SELECT u.user_id
                FROM users u
                INNER JOIN roles r ON r.role_id = u.role_id
                WHERE r.role_name = 'ROLE_ADMIN' AND u.account_status = 'ACTIVE'
                ORDER BY u.created_at ASC
                LIMIT 1
                """;
        return jdbcTemplate.query(sql, new MapSqlParameterSource(), (rs, rowNum) -> rs.getObject("user_id", UUID.class))
                .stream()
                .findFirst();
    }

    @Override
    public List<ReviewerSummary> findActiveFacultyReviewers() {
        String sql = """
                SELECT u.user_id, u.full_name, u.email
                FROM users u
                INNER JOIN roles r ON r.role_id = u.role_id
                WHERE r.role_name = 'ROLE_FACULTY' AND u.account_status = 'ACTIVE'
                ORDER BY u.full_name ASC, u.email ASC
                """;
        return jdbcTemplate.query(
                sql,
                new MapSqlParameterSource(),
                (rs, rowNum) -> new ReviewerSummary(
                        rs.getObject("user_id", UUID.class),
                        rs.getString("full_name"),
                        rs.getString("email")
                )
        );
    }
}

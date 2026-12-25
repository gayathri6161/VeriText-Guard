package com.veritextguard.repository;

import com.veritextguard.dto.AdminMetricsResponse;
import com.veritextguard.entity.JobStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.Map;

@Repository
public class JdbcAdminMetricsRepository implements AdminMetricsRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public JdbcAdminMetricsRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public AdminMetricsResponse collectAggregateMetrics() {
        long totalUsers = queryCount("SELECT COUNT(*) FROM users");
        long activeStudents = queryCount("""
                SELECT COUNT(*)
                FROM users u
                INNER JOIN roles r ON r.role_id = u.role_id
                WHERE r.role_name = 'ROLE_STUDENT' AND u.account_status = 'ACTIVE'
                """);
        long activeFaculty = queryCount("""
                SELECT COUNT(*)
                FROM users u
                INNER JOIN roles r ON r.role_id = u.role_id
                WHERE r.role_name = 'ROLE_FACULTY' AND u.account_status = 'ACTIVE'
                """);
        long pendingFaculty = queryCount("""
                SELECT COUNT(*)
                FROM users u
                INNER JOIN roles r ON r.role_id = u.role_id
                WHERE r.role_name = 'ROLE_FACULTY' AND u.account_status = 'PENDING_APPROVAL'
                """);
        long activeDocuments = queryCount("SELECT COUNT(*) FROM uploaded_documents WHERE deleted_at IS NULL");
        long totalCorpus = queryCount("SELECT COUNT(*) FROM dataset_provenance");
        long enabledCorpus = queryCount("SELECT COUNT(*) FROM dataset_provenance WHERE is_enabled = TRUE");

        Map<String, Long> jobsByStatus = new LinkedHashMap<>();
        for (JobStatus status : JobStatus.values()) {
            jobsByStatus.put(status.name(), 0L);
        }
        String jobCountsSql = "SELECT job_status, COUNT(*) AS cnt FROM processing_jobs GROUP BY job_status";
        jdbcTemplate.query(jobCountsSql, new MapSqlParameterSource(), rs -> {
            String status = rs.getString("job_status");
            long cnt = rs.getLong("cnt");
            jobsByStatus.put(status, cnt);
        });

        return new AdminMetricsResponse(
                totalUsers,
                activeStudents,
                activeFaculty,
                pendingFaculty,
                activeDocuments,
                totalCorpus,
                enabledCorpus,
                jobsByStatus
        );
    }

    private long queryCount(String sql) {
        Long count = jdbcTemplate.queryForObject(sql, new MapSqlParameterSource(), Long.class);
        return count != null ? count : 0L;
    }
}

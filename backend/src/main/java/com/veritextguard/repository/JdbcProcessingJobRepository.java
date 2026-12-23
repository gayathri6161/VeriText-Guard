package com.veritextguard.repository;

import com.veritextguard.dto.PagedResponse;
import com.veritextguard.entity.JobStatus;
import com.veritextguard.entity.ProcessingJobEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcProcessingJobRepository implements ProcessingJobRepository {

    private static final RowMapper<ProcessingJobEntity> JOB_MAPPER = (rs, rowNum) -> {
        Timestamp startedTs = rs.getTimestamp("started_at");
        Timestamp completedTs = rs.getTimestamp("completed_at");
        return new ProcessingJobEntity(
                rs.getObject("job_id", UUID.class),
                rs.getObject("document_id", UUID.class),
                rs.getObject("initiated_by_user_id", UUID.class),
                JobStatus.valueOf(rs.getString("job_status")),
                rs.getString("failure_code"),
                rs.getString("failure_message"),
                rs.getTimestamp("created_at").toInstant(),
                startedTs != null ? startedTs.toInstant() : null,
                completedTs != null ? completedTs.toInstant() : null,
                rs.getObject("duration_ms", Long.class)
        );
    };

    private static final RowMapper<AdminJobProjection> ADMIN_MAPPER = (rs, rowNum) -> {
        Timestamp startedTs = rs.getTimestamp("started_at");
        Timestamp completedTs = rs.getTimestamp("completed_at");
        return new AdminJobProjection(
                rs.getObject("job_id", UUID.class),
                rs.getObject("document_id", UUID.class),
                rs.getObject("initiated_by_user_id", UUID.class),
                JobStatus.valueOf(rs.getString("job_status")),
                rs.getString("failure_code"),
                rs.getString("failure_message"),
                rs.getTimestamp("created_at").toInstant(),
                startedTs != null ? startedTs.toInstant() : null,
                completedTs != null ? completedTs.toInstant() : null,
                rs.getObject("duration_ms", Long.class),
                rs.getString("declared_extension"),
                rs.getLong("file_size_bytes")
        );
    };

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public JdbcProcessingJobRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public ProcessingJobEntity save(ProcessingJobEntity job) {
        String sql = """
                INSERT INTO processing_jobs (
                    job_id, document_id, initiated_by_user_id, job_status,
                    failure_code, failure_message, created_at, started_at, completed_at, duration_ms
                )
                VALUES (
                    :jobId, :documentId, :initiatedByUserId, :jobStatus,
                    :failureCode, :failureMessage, :createdAt, :startedAt, :completedAt, :durationMs
                )
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("jobId", job.jobId())
                .addValue("documentId", job.documentId())
                .addValue("initiatedByUserId", job.initiatedByUserId())
                .addValue("jobStatus", job.jobStatus().name())
                .addValue("failureCode", job.failureCode(), Types.VARCHAR)
                .addValue("failureMessage", job.failureMessage(), Types.VARCHAR)
                .addValue("createdAt", Timestamp.from(job.createdAt()))
                .addValue("startedAt", job.startedAt() != null ? Timestamp.from(job.startedAt()) : null, Types.TIMESTAMP)
                .addValue("completedAt", job.completedAt() != null ? Timestamp.from(job.completedAt()) : null, Types.TIMESTAMP)
                .addValue("durationMs", job.durationMs(), Types.BIGINT);
        jdbcTemplate.update(sql, params);
        return job;
    }

    @Override
    public Optional<ProcessingJobEntity> findById(UUID jobId) {
        String sql = """
                SELECT job_id, document_id, initiated_by_user_id, job_status,
                       failure_code, failure_message, created_at, started_at, completed_at, duration_ms
                FROM processing_jobs
                WHERE job_id = :jobId
                """;
        return jdbcTemplate.query(sql, new MapSqlParameterSource("jobId", jobId), JOB_MAPPER)
                .stream()
                .findFirst();
    }

    @Override
    public boolean existsActiveJobForDocument(UUID documentId) {
        String sql = """
                SELECT COUNT(*)
                FROM processing_jobs
                WHERE document_id = :documentId
                  AND job_status IN ('PENDING', 'PROCESSING')
                """;
        Long count = jdbcTemplate.queryForObject(sql, new MapSqlParameterSource("documentId", documentId), Long.class);
        return count != null && count > 0;
    }

    @Override
    public boolean claimPendingJob(UUID jobId, Instant startedAt) {
        String sql = """
                UPDATE processing_jobs
                SET job_status = 'PROCESSING', started_at = :startedAt
                WHERE job_id = :jobId AND job_status = 'PENDING'
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("jobId", jobId)
                .addValue("startedAt", Timestamp.from(startedAt));
        return jdbcTemplate.update(sql, params) == 1;
    }

    @Override
    public boolean markCompleted(UUID jobId, Instant completedAt, long durationMs) {
        String sql = """
                UPDATE processing_jobs
                SET job_status = 'COMPLETED',
                    completed_at = :completedAt,
                    duration_ms = :durationMs,
                    failure_code = NULL,
                    failure_message = NULL
                WHERE job_id = :jobId AND job_status = 'PROCESSING'
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("jobId", jobId)
                .addValue("completedAt", Timestamp.from(completedAt))
                .addValue("durationMs", Math.max(0L, durationMs));
        return jdbcTemplate.update(sql, params) == 1;
    }

    @Override
    public boolean markFailedFromActive(
            UUID jobId,
            String failureCode,
            String failureMessage,
            Instant completedAt,
            Long durationMs
    ) {
        String sql = """
                UPDATE processing_jobs
                SET job_status = 'FAILED',
                    failure_code = :failureCode,
                    failure_message = :failureMessage,
                    completed_at = :completedAt,
                    duration_ms = :durationMs
                WHERE job_id = :jobId AND job_status IN ('PENDING', 'PROCESSING')
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("jobId", jobId)
                .addValue("failureCode", failureCode)
                .addValue("failureMessage", truncate(failureMessage, 500))
                .addValue("completedAt", Timestamp.from(completedAt))
                .addValue("durationMs", durationMs != null ? Math.max(0L, durationMs) : null, Types.BIGINT);
        return jdbcTemplate.update(sql, params) == 1;
    }

    @Override
    public boolean markStaleProcessingJobFailed(
            UUID jobId,
            Instant staleCutoff,
            Instant completedAt,
            String failureCode,
            String failureMessage
    ) {
        String sql = """
                UPDATE processing_jobs
                SET job_status = 'FAILED',
                    failure_code = :failureCode,
                    failure_message = :failureMessage,
                    completed_at = :completedAt,
                    duration_ms = GREATEST(0, CAST(EXTRACT(EPOCH FROM (CAST(:completedAt AS TIMESTAMPTZ) - COALESCE(started_at, created_at))) * 1000 AS BIGINT))
                WHERE job_id = :jobId
                  AND job_status = 'PROCESSING'
                  AND COALESCE(started_at, created_at) < :staleCutoff
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("jobId", jobId)
                .addValue("staleCutoff", Timestamp.from(staleCutoff))
                .addValue("completedAt", Timestamp.from(completedAt))
                .addValue("failureCode", failureCode)
                .addValue("failureMessage", truncate(failureMessage, 500));
        return jdbcTemplate.update(sql, params) == 1;
    }

    @Override
    public boolean markStalePendingJobFailed(
            UUID jobId,
            Instant staleCutoff,
            Instant completedAt,
            String failureCode,
            String failureMessage
    ) {
        String sql = """
                UPDATE processing_jobs
                SET job_status = 'FAILED',
                    failure_code = :failureCode,
                    failure_message = :failureMessage,
                    completed_at = :completedAt,
                    duration_ms = GREATEST(0, CAST(EXTRACT(EPOCH FROM (CAST(:completedAt AS TIMESTAMPTZ) - created_at)) * 1000 AS BIGINT))
                WHERE job_id = :jobId
                  AND job_status = 'PENDING'
                  AND created_at < :staleCutoff
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("jobId", jobId)
                .addValue("staleCutoff", Timestamp.from(staleCutoff))
                .addValue("completedAt", Timestamp.from(completedAt))
                .addValue("failureCode", failureCode)
                .addValue("failureMessage", truncate(failureMessage, 500));
        return jdbcTemplate.update(sql, params) == 1;
    }

    @Override
    public List<ProcessingJobEntity> findInFlightJobs() {
        String sql = """
                SELECT job_id, document_id, initiated_by_user_id, job_status,
                       failure_code, failure_message, created_at, started_at, completed_at, duration_ms
                FROM processing_jobs
                WHERE job_status IN ('PENDING', 'PROCESSING')
                ORDER BY created_at ASC
                """;
        return jdbcTemplate.query(sql, JOB_MAPPER);
    }

    @Override
    public PagedResponse<AdminJobProjection> findAllJobs(JobStatus statusFilter, int page, int size) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String where = "";
        if (statusFilter != null) {
            where = " WHERE pj.job_status = :jobStatus";
            params.addValue("jobStatus", statusFilter.name());
        }

        String fromClause = """
                FROM processing_jobs pj
                INNER JOIN document_metadata dm ON dm.document_id = pj.document_id
                """;
        String countSql = "SELECT COUNT(*) " + fromClause + where;
        Long totalObj = jdbcTemplate.queryForObject(countSql, params, Long.class);
        long totalElements = totalObj != null ? totalObj : 0L;

        params.addValue("limit", size);
        params.addValue("offset", (long) page * size);

        String selectSql = """
                SELECT pj.job_id, pj.document_id, pj.initiated_by_user_id, pj.job_status,
                       pj.failure_code, pj.failure_message, pj.created_at, pj.started_at,
                       pj.completed_at, pj.duration_ms, dm.declared_extension, dm.file_size_bytes
                """ + fromClause + where + " ORDER BY pj.created_at DESC LIMIT :limit OFFSET :offset";

        List<AdminJobProjection> content = jdbcTemplate.query(selectSql, params, ADMIN_MAPPER);
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
        return new PagedResponse<>(content, page, size, totalElements, totalPages);
    }

    private static String truncate(String value, int maxLen) {
        if (value == null || value.length() <= maxLen) {
            return value;
        }
        return value.substring(0, maxLen);
    }
}

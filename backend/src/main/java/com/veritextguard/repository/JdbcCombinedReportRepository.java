package com.veritextguard.repository;

import com.veritextguard.entity.CombinedReportEntity;
import com.veritextguard.entity.ReportFormat;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.sql.Types;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcCombinedReportRepository implements CombinedReportRepository {

    private static final RowMapper<CombinedReportEntity> MAPPER = (rs, rowNum) -> new CombinedReportEntity(
            rs.getObject("report_id", UUID.class),
            rs.getObject("job_id", UUID.class),
            rs.getObject("plagiarism_result_id", UUID.class),
            rs.getObject("ai_result_id", UUID.class),
            ReportFormat.valueOf(rs.getString("report_format")),
            rs.getString("human_review_notice"),
            rs.getString("report_storage_key"),
            rs.getTimestamp("generated_at").toInstant()
    );

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public JdbcCombinedReportRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public CombinedReportEntity save(CombinedReportEntity report) {
        String sql = """
                INSERT INTO combined_reports (
                    report_id, job_id, plagiarism_result_id, ai_result_id,
                    report_format, human_review_notice, report_storage_key, generated_at
                )
                VALUES (
                    :reportId, :jobId, :plagiarismResultId, :aiResultId,
                    :reportFormat, :humanReviewNotice, :reportStorageKey, :generatedAt
                )
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("reportId", report.reportId())
                .addValue("jobId", report.jobId())
                .addValue("plagiarismResultId", report.plagiarismResultId())
                .addValue("aiResultId", report.aiResultId())
                .addValue("reportFormat", report.reportFormat().name())
                .addValue("humanReviewNotice", report.humanReviewNotice())
                .addValue("reportStorageKey", report.reportStorageKey(), Types.VARCHAR)
                .addValue("generatedAt", Timestamp.from(report.generatedAt()));
        jdbcTemplate.update(sql, params);
        return report;
    }

    @Override
    public Optional<CombinedReportEntity> findById(UUID reportId) {
        String sql = """
                SELECT report_id, job_id, plagiarism_result_id, ai_result_id,
                       report_format, human_review_notice, report_storage_key, generated_at
                FROM combined_reports
                WHERE report_id = :reportId
                """;
        return jdbcTemplate.query(sql, new MapSqlParameterSource("reportId", reportId), MAPPER)
                .stream()
                .findFirst();
    }

    @Override
    public Optional<CombinedReportEntity> findByJobId(UUID jobId) {
        String sql = """
                SELECT report_id, job_id, plagiarism_result_id, ai_result_id,
                       report_format, human_review_notice, report_storage_key, generated_at
                FROM combined_reports
                WHERE job_id = :jobId
                """;
        return jdbcTemplate.query(sql, new MapSqlParameterSource("jobId", jobId), MAPPER)
                .stream()
                .findFirst();
    }
}

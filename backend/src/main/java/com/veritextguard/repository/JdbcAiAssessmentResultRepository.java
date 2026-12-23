package com.veritextguard.repository;

import com.veritextguard.entity.AiAssessmentResultEntity;
import com.veritextguard.entity.LikelihoodBand;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcAiAssessmentResultRepository implements AiAssessmentResultRepository {

    private static final RowMapper<AiAssessmentResultEntity> MAPPER = (rs, rowNum) -> new AiAssessmentResultEntity(
            rs.getObject("ai_result_id", UUID.class),
            rs.getObject("job_id", UUID.class),
            rs.getBigDecimal("ai_likelihood_score"),
            LikelihoodBand.valueOf(rs.getString("likelihood_band")),
            rs.getString("signal_breakdown"),
            rs.getString("probabilistic_disclaimer"),
            rs.getString("model_version"),
            rs.getTimestamp("created_at").toInstant()
    );

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public JdbcAiAssessmentResultRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public AiAssessmentResultEntity save(AiAssessmentResultEntity result) {
        String sql = """
                INSERT INTO ai_assessment_results (
                    ai_result_id, job_id, ai_likelihood_score, likelihood_band,
                    signal_breakdown, probabilistic_disclaimer, model_version, created_at
                )
                VALUES (
                    :aiResultId, :jobId, :aiLikelihoodScore, :likelihoodBand,
                    CAST(:signalBreakdown AS jsonb), :probabilisticDisclaimer, :modelVersion, :createdAt
                )
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("aiResultId", result.aiResultId())
                .addValue("jobId", result.jobId())
                .addValue("aiLikelihoodScore", result.aiLikelihoodScore())
                .addValue("likelihoodBand", result.likelihoodBand().name())
                .addValue("signalBreakdown", result.signalBreakdownJson())
                .addValue("probabilisticDisclaimer", result.probabilisticDisclaimer())
                .addValue("modelVersion", result.modelVersion())
                .addValue("createdAt", Timestamp.from(result.createdAt()));
        jdbcTemplate.update(sql, params);
        return result;
    }

    @Override
    public Optional<AiAssessmentResultEntity> findByJobId(UUID jobId) {
        String sql = """
                SELECT ai_result_id, job_id, ai_likelihood_score, likelihood_band,
                       signal_breakdown::text AS signal_breakdown, probabilistic_disclaimer, model_version, created_at
                FROM ai_assessment_results
                WHERE job_id = :jobId
                """;
        return jdbcTemplate.query(sql, new MapSqlParameterSource("jobId", jobId), MAPPER)
                .stream()
                .findFirst();
    }

    @Override
    public Optional<AiAssessmentResultEntity> findById(UUID aiResultId) {
        String sql = """
                SELECT ai_result_id, job_id, ai_likelihood_score, likelihood_band,
                       signal_breakdown::text AS signal_breakdown, probabilistic_disclaimer, model_version, created_at
                FROM ai_assessment_results
                WHERE ai_result_id = :aiResultId
                """;
        return jdbcTemplate.query(sql, new MapSqlParameterSource("aiResultId", aiResultId), MAPPER)
                .stream()
                .findFirst();
    }
}

package com.veritextguard.repository;

import com.veritextguard.entity.PlagiarismMatchEntity;
import com.veritextguard.entity.PlagiarismResultEntity;
import com.veritextguard.entity.SimilarityBand;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcPlagiarismResultRepository implements PlagiarismResultRepository {

    private static final RowMapper<PlagiarismResultEntity> RESULT_MAPPER = (rs, rowNum) -> new PlagiarismResultEntity(
            rs.getObject("plagiarism_result_id", UUID.class),
            rs.getObject("job_id", UUID.class),
            rs.getBigDecimal("overall_similarity_pct"),
            SimilarityBand.valueOf(rs.getString("similarity_band")),
            rs.getInt("corpus_doc_count"),
            rs.getString("corpus_scope_notice"),
            rs.getString("algorithm_version"),
            rs.getTimestamp("created_at").toInstant()
    );

    private static final RowMapper<PlagiarismMatchDetail> MATCH_DETAIL_MAPPER = (rs, rowNum) -> new PlagiarismMatchDetail(
            rs.getObject("match_id", UUID.class),
            rs.getObject("corpus_entry_id", UUID.class),
            rs.getString("external_doc_code"),
            rs.getString("source_title"),
            rs.getBigDecimal("match_similarity_pct"),
            rs.getInt("submitted_start_offset"),
            rs.getInt("submitted_end_offset"),
            rs.getString("matched_excerpt")
    );

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public JdbcPlagiarismResultRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public PlagiarismResultEntity saveResult(PlagiarismResultEntity result) {
        String sql = """
                INSERT INTO plagiarism_results (
                    plagiarism_result_id, job_id, overall_similarity_pct, similarity_band,
                    corpus_doc_count, corpus_scope_notice, algorithm_version, created_at
                )
                VALUES (
                    :plagiarismResultId, :jobId, :overallSimilarityPct, :similarityBand,
                    :corpusDocCount, :corpusScopeNotice, :algorithmVersion, :createdAt
                )
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("plagiarismResultId", result.plagiarismResultId())
                .addValue("jobId", result.jobId())
                .addValue("overallSimilarityPct", result.overallSimilarityPct())
                .addValue("similarityBand", result.similarityBand().name())
                .addValue("corpusDocCount", result.corpusDocCount())
                .addValue("corpusScopeNotice", result.corpusScopeNotice())
                .addValue("algorithmVersion", result.algorithmVersion())
                .addValue("createdAt", Timestamp.from(result.createdAt()));
        jdbcTemplate.update(sql, params);
        return result;
    }

    @Override
    public void saveMatches(List<PlagiarismMatchEntity> matches) {
        if (matches == null || matches.isEmpty()) {
            return;
        }
        String sql = """
                INSERT INTO plagiarism_matches (
                    match_id, plagiarism_result_id, corpus_entry_id, match_similarity_pct,
                    submitted_start_offset, submitted_end_offset, matched_excerpt
                )
                VALUES (
                    :matchId, :plagiarismResultId, :corpusEntryId, :matchSimilarityPct,
                    :submittedStartOffset, :submittedEndOffset, :matchedExcerpt
                )
                """;
        SqlParameterSource[] batch = matches.stream()
                .map(m -> new MapSqlParameterSource()
                        .addValue("matchId", m.matchId())
                        .addValue("plagiarismResultId", m.plagiarismResultId())
                        .addValue("corpusEntryId", m.corpusEntryId())
                        .addValue("matchSimilarityPct", m.matchSimilarityPct())
                        .addValue("submittedStartOffset", m.submittedStartOffset())
                        .addValue("submittedEndOffset", m.submittedEndOffset())
                        .addValue("matchedExcerpt", m.matchedExcerpt()))
                .toArray(SqlParameterSource[]::new);
        jdbcTemplate.batchUpdate(sql, batch);
    }

    @Override
    public Optional<PlagiarismResultEntity> findByJobId(UUID jobId) {
        String sql = """
                SELECT plagiarism_result_id, job_id, overall_similarity_pct, similarity_band,
                       corpus_doc_count, corpus_scope_notice, algorithm_version, created_at
                FROM plagiarism_results
                WHERE job_id = :jobId
                """;
        return jdbcTemplate.query(sql, new MapSqlParameterSource("jobId", jobId), RESULT_MAPPER)
                .stream()
                .findFirst();
    }

    @Override
    public Optional<PlagiarismResultEntity> findById(UUID plagiarismResultId) {
        String sql = """
                SELECT plagiarism_result_id, job_id, overall_similarity_pct, similarity_band,
                       corpus_doc_count, corpus_scope_notice, algorithm_version, created_at
                FROM plagiarism_results
                WHERE plagiarism_result_id = :plagiarismResultId
                """;
        return jdbcTemplate.query(sql, new MapSqlParameterSource("plagiarismResultId", plagiarismResultId), RESULT_MAPPER)
                .stream()
                .findFirst();
    }

    @Override
    public List<PlagiarismMatchDetail> findMatchesWithSourceByResultId(UUID plagiarismResultId) {
        String sql = """
                SELECT pm.match_id, pm.corpus_entry_id, dp.external_doc_code, dp.title AS source_title,
                       pm.match_similarity_pct, pm.submitted_start_offset, pm.submitted_end_offset,
                       pm.matched_excerpt
                FROM plagiarism_matches pm
                INNER JOIN dataset_provenance dp ON dp.corpus_entry_id = pm.corpus_entry_id
                WHERE pm.plagiarism_result_id = :plagiarismResultId
                ORDER BY pm.submitted_start_offset ASC
                """;
        return jdbcTemplate.query(sql, new MapSqlParameterSource("plagiarismResultId", plagiarismResultId), MATCH_DETAIL_MAPPER);
    }

    @Override
    public void purgeMatchedExcerptsByDocumentId(UUID documentId) {
        String sql = """
                UPDATE plagiarism_matches
                SET matched_excerpt = '[PURGED]'
                WHERE plagiarism_result_id IN (
                    SELECT pr.plagiarism_result_id
                    FROM plagiarism_results pr
                    INNER JOIN processing_jobs pj ON pj.job_id = pr.job_id
                    WHERE pj.document_id = :documentId
                )
                """;
        jdbcTemplate.update(sql, new MapSqlParameterSource("documentId", documentId));
    }
}

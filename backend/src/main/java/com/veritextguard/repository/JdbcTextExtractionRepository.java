package com.veritextguard.repository;

import com.veritextguard.entity.ExtractionStatus;
import com.veritextguard.entity.TextExtractionRecordEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.sql.Types;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcTextExtractionRepository implements TextExtractionRepository {

    private static final RowMapper<TextExtractionRecordEntity> MAPPER = (rs, rowNum) -> new TextExtractionRecordEntity(
            rs.getObject("extraction_id", UUID.class),
            rs.getObject("document_id", UUID.class),
            rs.getString("extracted_text"),
            rs.getInt("word_count"),
            rs.getInt("character_count"),
            ExtractionStatus.valueOf(rs.getString("extraction_status")),
            rs.getString("extraction_method"),
            rs.getString("error_detail"),
            rs.getTimestamp("extracted_at").toInstant()
    );

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public JdbcTextExtractionRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public TextExtractionRecordEntity save(TextExtractionRecordEntity record) {
        String sql = """
                INSERT INTO text_extraction_records (
                    extraction_id, document_id, extracted_text, word_count, character_count,
                    extraction_status, extraction_method, error_detail, extracted_at
                )
                VALUES (
                    :extractionId, :documentId, :extractedText, :wordCount, :characterCount,
                    :extractionStatus, :extractionMethod, :errorDetail, :extractedAt
                )
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("extractionId", record.extractionId())
                .addValue("documentId", record.documentId())
                .addValue("extractedText", record.extractedText(), Types.VARCHAR)
                .addValue("wordCount", record.wordCount())
                .addValue("characterCount", record.characterCount())
                .addValue("extractionStatus", record.extractionStatus().name())
                .addValue("extractionMethod", record.extractionMethod())
                .addValue("errorDetail", record.errorDetail(), Types.VARCHAR)
                .addValue("extractedAt", Timestamp.from(record.extractedAt()));
        jdbcTemplate.update(sql, params);
        return record;
    }

    @Override
    public Optional<TextExtractionRecordEntity> findByDocumentId(UUID documentId) {
        String sql = """
                SELECT extraction_id, document_id, extracted_text, word_count, character_count,
                       extraction_status, extraction_method, error_detail, extracted_at
                FROM text_extraction_records
                WHERE document_id = :documentId
                """;
        return jdbcTemplate.query(sql, new MapSqlParameterSource("documentId", documentId), MAPPER)
                .stream()
                .findFirst();
    }

    @Override
    public void purgeExtractedTextByDocumentId(UUID documentId) {
        String sql = "UPDATE text_extraction_records SET extracted_text = NULL WHERE document_id = :documentId";
        jdbcTemplate.update(sql, new MapSqlParameterSource("documentId", documentId));
    }
}

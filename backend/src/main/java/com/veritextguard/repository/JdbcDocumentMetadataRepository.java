package com.veritextguard.repository;

import com.veritextguard.entity.DocumentMetadataEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcDocumentMetadataRepository implements DocumentMetadataRepository {

    private static final RowMapper<DocumentMetadataEntity> MAPPER = (rs, rowNum) -> new DocumentMetadataEntity(
            rs.getObject("metadata_id", UUID.class),
            rs.getObject("document_id", UUID.class),
            rs.getString("document_title"),
            rs.getString("course_or_context_tag"),
            rs.getString("original_filename"),
            rs.getString("declared_extension"),
            rs.getString("detected_mime_type"),
            rs.getLong("file_size_bytes"),
            rs.getString("language_hint")
    );

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public JdbcDocumentMetadataRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public DocumentMetadataEntity save(DocumentMetadataEntity metadata) {
        String sql = """
                INSERT INTO document_metadata (
                    metadata_id, document_id, document_title, course_or_context_tag,
                    original_filename, declared_extension, detected_mime_type,
                    file_size_bytes, language_hint
                )
                VALUES (
                    :metadataId, :documentId, :documentTitle, :courseOrContextTag,
                    :originalFilename, :declaredExtension, :detectedMimeType,
                    :fileSizeBytes, :languageHint
                )
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("metadataId", metadata.metadataId())
                .addValue("documentId", metadata.documentId())
                .addValue("documentTitle", metadata.documentTitle())
                .addValue("courseOrContextTag", metadata.courseOrContextTag(), Types.VARCHAR)
                .addValue("originalFilename", metadata.originalFilename())
                .addValue("declaredExtension", metadata.declaredExtension())
                .addValue("detectedMimeType", metadata.detectedMimeType())
                .addValue("fileSizeBytes", metadata.fileSizeBytes())
                .addValue("languageHint", metadata.languageHint(), Types.VARCHAR);
        jdbcTemplate.update(sql, params);
        return metadata;
    }

    @Override
    public Optional<DocumentMetadataEntity> findByDocumentId(UUID documentId) {
        String sql = """
                SELECT metadata_id, document_id, document_title, course_or_context_tag,
                       original_filename, declared_extension, detected_mime_type,
                       file_size_bytes, language_hint
                FROM document_metadata
                WHERE document_id = :documentId
                """;
        return jdbcTemplate.query(sql, new MapSqlParameterSource("documentId", documentId), MAPPER)
                .stream()
                .findFirst();
    }
}

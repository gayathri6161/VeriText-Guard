package com.veritextguard.repository;

import com.veritextguard.dto.PagedResponse;
import com.veritextguard.entity.ExtractionStatus;
import com.veritextguard.entity.RoleName;
import com.veritextguard.entity.UploadedDocumentEntity;
import com.veritextguard.entity.ValidationStatus;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcUploadedDocumentRepository implements UploadedDocumentRepository {

    private static final RowMapper<UploadedDocumentEntity> DOC_MAPPER = (rs, rowNum) -> {
        Timestamp deletedTs = rs.getTimestamp("deleted_at");
        return new UploadedDocumentEntity(
                rs.getObject("document_id", UUID.class),
                rs.getObject("owner_user_id", UUID.class),
                rs.getObject("authorized_reviewer_id", UUID.class),
                rs.getString("storage_key"),
                rs.getString("sha256_checksum").trim(),
                ValidationStatus.valueOf(rs.getString("validation_status")),
                rs.getTimestamp("retention_expires_at").toInstant(),
                rs.getTimestamp("uploaded_at").toInstant(),
                deletedTs != null ? deletedTs.toInstant() : null
        );
    };

    private static final RowMapper<DocumentSummaryProjection> SUMMARY_MAPPER = (rs, rowNum) -> {
        String extStatus = rs.getString("extraction_status");
        Integer wordCount = rs.getObject("word_count", Integer.class);
        return new DocumentSummaryProjection(
                rs.getObject("document_id", UUID.class),
                rs.getObject("owner_user_id", UUID.class),
                rs.getObject("authorized_reviewer_id", UUID.class),
                rs.getString("document_title"),
                rs.getString("course_or_context_tag"),
                rs.getString("original_filename"),
                rs.getString("declared_extension"),
                rs.getLong("file_size_bytes"),
                ValidationStatus.valueOf(rs.getString("validation_status")),
                extStatus != null ? ExtractionStatus.valueOf(extStatus) : null,
                wordCount,
                rs.getTimestamp("uploaded_at").toInstant()
        );
    };

    private static final RowMapper<DocumentDetailProjection> DETAIL_MAPPER = (rs, rowNum) -> {
        String extStatus = rs.getString("extraction_status");
        Timestamp extractedTs = rs.getTimestamp("extracted_at");
        return new DocumentDetailProjection(
                rs.getObject("document_id", UUID.class),
                rs.getObject("owner_user_id", UUID.class),
                rs.getObject("authorized_reviewer_id", UUID.class),
                rs.getString("storage_key"),
                rs.getString("sha256_checksum").trim(),
                ValidationStatus.valueOf(rs.getString("validation_status")),
                rs.getTimestamp("retention_expires_at").toInstant(),
                rs.getTimestamp("uploaded_at").toInstant(),
                rs.getString("document_title"),
                rs.getString("course_or_context_tag"),
                rs.getString("original_filename"),
                rs.getString("declared_extension"),
                rs.getString("detected_mime_type"),
                rs.getLong("file_size_bytes"),
                rs.getString("language_hint"),
                extStatus != null ? ExtractionStatus.valueOf(extStatus) : null,
                rs.getString("extraction_method"),
                rs.getObject("word_count", Integer.class),
                rs.getObject("character_count", Integer.class),
                extractedTs != null ? extractedTs.toInstant() : null
        );
    };

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public JdbcUploadedDocumentRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public UploadedDocumentEntity save(UploadedDocumentEntity document) {
        String sql = """
                INSERT INTO uploaded_documents (
                    document_id, owner_user_id, authorized_reviewer_id, storage_key,
                    sha256_checksum, validation_status, retention_expires_at, uploaded_at, deleted_at
                )
                VALUES (
                    :documentId, :ownerUserId, :authorizedReviewerId, :storageKey,
                    :sha256Checksum, :validationStatus, :retentionExpiresAt, :uploadedAt, :deletedAt
                )
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("documentId", document.documentId())
                .addValue("ownerUserId", document.ownerUserId())
                .addValue("authorizedReviewerId", document.authorizedReviewerId(), Types.OTHER)
                .addValue("storageKey", document.storageKey())
                .addValue("sha256Checksum", document.sha256Checksum())
                .addValue("validationStatus", document.validationStatus().name())
                .addValue("retentionExpiresAt", Timestamp.from(document.retentionExpiresAt()))
                .addValue("uploadedAt", Timestamp.from(document.uploadedAt()))
                .addValue("deletedAt", document.deletedAt() != null ? Timestamp.from(document.deletedAt()) : null, Types.TIMESTAMP);
        jdbcTemplate.update(sql, params);
        return document;
    }

    @Override
    public Optional<UploadedDocumentEntity> findActiveById(UUID documentId) {
        String sql = """
                SELECT document_id, owner_user_id, authorized_reviewer_id, storage_key,
                       sha256_checksum, validation_status, retention_expires_at, uploaded_at, deleted_at
                FROM uploaded_documents
                WHERE document_id = :documentId AND deleted_at IS NULL
                """;
        return jdbcTemplate.query(sql, new MapSqlParameterSource("documentId", documentId), DOC_MAPPER)
                .stream()
                .findFirst();
    }

    @Override
    public Optional<UploadedDocumentEntity> findActiveByOwnerAndSha256(UUID ownerUserId, String sha256Checksum) {
        String sql = """
                SELECT document_id, owner_user_id, authorized_reviewer_id, storage_key,
                       sha256_checksum, validation_status, retention_expires_at, uploaded_at, deleted_at
                FROM uploaded_documents
                WHERE owner_user_id = :ownerUserId
                  AND sha256_checksum = :sha256Checksum
                  AND deleted_at IS NULL
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("ownerUserId", ownerUserId)
                .addValue("sha256Checksum", sha256Checksum);
        return jdbcTemplate.query(sql, params, DOC_MAPPER).stream().findFirst();
    }

    @Override
    public PagedResponse<DocumentSummaryProjection> findAccessibleDocuments(
            UUID currentUserId,
            RoleName currentRole,
            String search,
            int page,
            int size
    ) {
        if (currentUserId == null || currentRole == null || currentRole == RoleName.ROLE_ADMIN) {
            return new PagedResponse<>(List.of(), page, size, 0L, 0);
        }

        String scopeClause = switch (currentRole) {
            case ROLE_STUDENT -> "d.owner_user_id = :currentUserId";
            case ROLE_FACULTY -> "(d.owner_user_id = :currentUserId OR d.authorized_reviewer_id = :currentUserId)";
            case ROLE_ADMIN -> "1 = 0";
        };

        MapSqlParameterSource params = new MapSqlParameterSource("currentUserId", currentUserId);
        StringBuilder where = new StringBuilder(" WHERE d.deleted_at IS NULL AND ").append(scopeClause);
        if (StringUtils.hasText(search)) {
            where.append("""
                     AND (
                        LOWER(m.document_title) LIKE :search
                        OR LOWER(m.original_filename) LIKE :search
                        OR LOWER(COALESCE(m.course_or_context_tag, '')) LIKE :search
                    )""");
            params.addValue("search", "%" + search.trim().toLowerCase() + "%");
        }

        String fromClause = """
                FROM uploaded_documents d
                INNER JOIN document_metadata m ON m.document_id = d.document_id
                LEFT JOIN text_extraction_records e ON e.document_id = d.document_id
                """;

        String countSql = "SELECT COUNT(*) " + fromClause + where;
        Long totalObj = jdbcTemplate.queryForObject(countSql, params, Long.class);
        long totalElements = totalObj != null ? totalObj : 0L;

        params.addValue("limit", size);
        params.addValue("offset", (long) page * size);

        String selectSql = """
                SELECT d.document_id, d.owner_user_id, d.authorized_reviewer_id,
                       m.document_title, m.course_or_context_tag, m.original_filename,
                       m.declared_extension, m.file_size_bytes, d.validation_status,
                       e.extraction_status, e.word_count, d.uploaded_at
                """ + fromClause + where + " ORDER BY d.uploaded_at DESC LIMIT :limit OFFSET :offset";

        List<DocumentSummaryProjection> content = jdbcTemplate.query(selectSql, params, SUMMARY_MAPPER);
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
        return new PagedResponse<>(content, page, size, totalElements, totalPages);
    }

    @Override
    public Optional<DocumentDetailProjection> findActiveDetailById(UUID documentId) {
        String sql = """
                SELECT d.document_id, d.owner_user_id, d.authorized_reviewer_id, d.storage_key,
                       d.sha256_checksum, d.validation_status, d.retention_expires_at, d.uploaded_at,
                       m.document_title, m.course_or_context_tag, m.original_filename,
                       m.declared_extension, m.detected_mime_type, m.file_size_bytes, m.language_hint,
                       e.extraction_status, e.extraction_method, e.word_count, e.character_count, e.extracted_at
                FROM uploaded_documents d
                INNER JOIN document_metadata m ON m.document_id = d.document_id
                LEFT JOIN text_extraction_records e ON e.document_id = d.document_id
                WHERE d.document_id = :documentId AND d.deleted_at IS NULL
                """;
        return jdbcTemplate.query(sql, new MapSqlParameterSource("documentId", documentId), DETAIL_MAPPER)
                .stream()
                .findFirst();
    }

    @Override
    public boolean updateAuthorizedReviewer(UUID documentId, UUID reviewerId) {
        String sql = """
                UPDATE uploaded_documents
                SET authorized_reviewer_id = :reviewerId
                WHERE document_id = :documentId AND deleted_at IS NULL
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("reviewerId", reviewerId, Types.OTHER)
                .addValue("documentId", documentId);
        return jdbcTemplate.update(sql, params) > 0;
    }

    @Override
    public boolean softDelete(UUID documentId, Instant deletedAt) {
        String sql = """
                UPDATE uploaded_documents
                SET deleted_at = :deletedAt,
                    validation_status = 'DELETED',
                    authorized_reviewer_id = NULL
                WHERE document_id = :documentId AND deleted_at IS NULL
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("deletedAt", Timestamp.from(deletedAt))
                .addValue("documentId", documentId);
        return jdbcTemplate.update(sql, params) > 0;
    }

    @Override
    public List<String> findDeletedStorageKeys() {
        String sql = "SELECT storage_key FROM uploaded_documents WHERE deleted_at IS NOT NULL";
        return jdbcTemplate.query(sql, (rs, rowNum) -> rs.getString("storage_key"));
    }

    @Override
    public boolean existsActiveByStorageKey(String storageKey) {
        String sql = "SELECT COUNT(*) FROM uploaded_documents WHERE storage_key = :storageKey AND deleted_at IS NULL";
        Long count = jdbcTemplate.queryForObject(sql, new MapSqlParameterSource("storageKey", storageKey), Long.class);
        return count != null && count > 0;
    }

    @Override
    public List<ExpiredDocumentRef> findExpiredActiveDocuments(Instant now) {
        String sql = """
                SELECT document_id, storage_key
                FROM uploaded_documents
                WHERE deleted_at IS NULL
                  AND retention_expires_at <= :now
                ORDER BY retention_expires_at ASC
                """;
        return jdbcTemplate.query(
                sql,
                new MapSqlParameterSource("now", Timestamp.from(now)),
                (rs, rowNum) -> new ExpiredDocumentRef(
                        rs.getObject("document_id", UUID.class),
                        rs.getString("storage_key")
                )
        );
    }
}

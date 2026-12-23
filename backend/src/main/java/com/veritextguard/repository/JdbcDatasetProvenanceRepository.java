package com.veritextguard.repository;

import com.veritextguard.dto.PagedResponse;
import com.veritextguard.entity.CorpusSourceType;
import com.veritextguard.entity.DatasetProvenanceEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcDatasetProvenanceRepository implements DatasetProvenanceRepository {

    private static final RowMapper<DatasetProvenanceEntity> MAPPER = (rs, rowNum) -> new DatasetProvenanceEntity(
            rs.getObject("corpus_entry_id", UUID.class),
            rs.getString("external_doc_code"),
            rs.getString("title"),
            rs.getString("dataset_category"),
            CorpusSourceType.valueOf(rs.getString("source_type")),
            rs.getString("license_status"),
            rs.getString("source_url_or_ref"),
            rs.getString("indexed_text"),
            rs.getBoolean("is_enabled"),
            rs.getObject("added_by_user_id", UUID.class),
            rs.getTimestamp("ingested_at").toInstant()
    );

    private static final String BASE_SELECT = """
            SELECT corpus_entry_id, external_doc_code, title, dataset_category, source_type,
                   license_status, source_url_or_ref, indexed_text, is_enabled, added_by_user_id, ingested_at
            FROM dataset_provenance
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public JdbcDatasetProvenanceRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public DatasetProvenanceEntity save(DatasetProvenanceEntity entry) {
        String sql = """
                INSERT INTO dataset_provenance (
                    corpus_entry_id, external_doc_code, title, dataset_category, source_type,
                    license_status, source_url_or_ref, indexed_text, is_enabled, added_by_user_id, ingested_at
                )
                VALUES (
                    :corpusEntryId, :externalDocCode, :title, :datasetCategory, :sourceType,
                    :licenseStatus, :sourceUrlOrRef, :indexedText, :isEnabled, :addedByUserId, :ingestedAt
                )
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("corpusEntryId", entry.corpusEntryId())
                .addValue("externalDocCode", entry.externalDocCode())
                .addValue("title", entry.title())
                .addValue("datasetCategory", entry.datasetCategory())
                .addValue("sourceType", entry.sourceType().name())
                .addValue("licenseStatus", entry.licenseStatus())
                .addValue("sourceUrlOrRef", entry.sourceUrlOrRef())
                .addValue("indexedText", entry.indexedText())
                .addValue("isEnabled", entry.enabled())
                .addValue("addedByUserId", entry.addedByUserId(), Types.OTHER)
                .addValue("ingestedAt", Timestamp.from(entry.ingestedAt()));
        jdbcTemplate.update(sql, params);
        return entry;
    }

    @Override
    public Optional<DatasetProvenanceEntity> findById(UUID corpusEntryId) {
        String sql = BASE_SELECT + " WHERE corpus_entry_id = :corpusEntryId";
        return jdbcTemplate.query(sql, new MapSqlParameterSource("corpusEntryId", corpusEntryId), MAPPER)
                .stream()
                .findFirst();
    }

    @Override
    public Optional<DatasetProvenanceEntity> findByExternalDocCode(String externalDocCode) {
        String sql = BASE_SELECT + " WHERE external_doc_code = :externalDocCode";
        return jdbcTemplate.query(sql, new MapSqlParameterSource("externalDocCode", externalDocCode), MAPPER)
                .stream()
                .findFirst();
    }

    @Override
    public List<DatasetProvenanceEntity> findAllEnabled() {
        String sql = BASE_SELECT + " WHERE is_enabled = TRUE ORDER BY external_doc_code ASC";
        return jdbcTemplate.query(sql, MAPPER);
    }

    @Override
    public long countEnabled() {
        String sql = "SELECT COUNT(*) FROM dataset_provenance WHERE is_enabled = TRUE";
        Long count = jdbcTemplate.queryForObject(sql, new MapSqlParameterSource(), Long.class);
        return count != null ? count : 0L;
    }

    @Override
    public PagedResponse<DatasetProvenanceEntity> findPaged(
            CorpusSourceType sourceType,
            Boolean enabledOnly,
            String search,
            int page,
            int size
    ) {
        List<String> predicates = new ArrayList<>();
        MapSqlParameterSource params = new MapSqlParameterSource();

        if (sourceType != null) {
            predicates.add("source_type = :sourceType");
            params.addValue("sourceType", sourceType.name());
        }
        if (enabledOnly != null) {
            predicates.add("is_enabled = :enabled");
            params.addValue("enabled", enabledOnly);
        }
        if (StringUtils.hasText(search)) {
            predicates.add("(LOWER(external_doc_code) LIKE :search OR LOWER(title) LIKE :search OR LOWER(dataset_category) LIKE :search)");
            params.addValue("search", "%" + search.trim().toLowerCase() + "%");
        }

        String whereClause = predicates.isEmpty() ? "" : " WHERE " + String.join(" AND ", predicates);
        String countSql = "SELECT COUNT(*) FROM dataset_provenance" + whereClause;
        Long totalObj = jdbcTemplate.queryForObject(countSql, params, Long.class);
        long totalElements = totalObj != null ? totalObj : 0L;

        params.addValue("limit", size);
        params.addValue("offset", (long) page * size);

        String selectSql = BASE_SELECT + whereClause + " ORDER BY ingested_at DESC, external_doc_code ASC LIMIT :limit OFFSET :offset";
        List<DatasetProvenanceEntity> content = jdbcTemplate.query(selectSql, params, MAPPER);
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
        return new PagedResponse<>(content, page, size, totalElements, totalPages);
    }

    @Override
    public boolean updateEnabledStatus(UUID corpusEntryId, boolean enabled) {
        String sql = "UPDATE dataset_provenance SET is_enabled = :enabled WHERE corpus_entry_id = :corpusEntryId";
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("enabled", enabled)
                .addValue("corpusEntryId", corpusEntryId);
        return jdbcTemplate.update(sql, params) > 0;
    }
}

package com.veritextguard.repository;

import com.veritextguard.dto.HistoryItemResponse;
import com.veritextguard.dto.PagedResponse;
import com.veritextguard.entity.JobStatus;
import com.veritextguard.entity.LikelihoodBand;
import com.veritextguard.entity.RoleName;
import com.veritextguard.entity.SimilarityBand;
import com.veritextguard.entity.ValidationStatus;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public class JdbcHistoryRepository implements HistoryRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public JdbcHistoryRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public PagedResponse<HistoryItemResponse> findHistory(
            UUID currentUserId,
            RoleName currentRole,
            JobStatus statusFilter,
            String search,
            Instant fromDate,
            Instant toDate,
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

        if (statusFilter != null) {
            where.append(" AND lj.job_status = :jobStatus");
            params.addValue("jobStatus", statusFilter.name());
        }
        if (StringUtils.hasText(search)) {
            where.append("""
                     AND (
                        LOWER(dm.document_title) LIKE :search
                        OR LOWER(COALESCE(dm.course_or_context_tag, '')) LIKE :search
                        OR LOWER(dm.original_filename) LIKE :search
                    )""");
            params.addValue("search", "%" + search.trim().toLowerCase() + "%");
        }
        if (fromDate != null) {
            where.append(" AND COALESCE(lj.completed_at, d.uploaded_at) >= :fromDate");
            params.addValue("fromDate", Timestamp.from(fromDate));
        }
        if (toDate != null) {
            where.append(" AND COALESCE(lj.completed_at, d.uploaded_at) <= :toDate");
            params.addValue("toDate", Timestamp.from(toDate));
        }

        // LATERAL joins only the single latest job per active document to avoid duplicate history rows.
        String fromClause = """
                FROM uploaded_documents d
                INNER JOIN document_metadata dm ON dm.document_id = d.document_id
                LEFT JOIN LATERAL (
                    SELECT pj.job_id, pj.job_status, pj.created_at, pj.completed_at
                    FROM processing_jobs pj
                    WHERE pj.document_id = d.document_id
                    ORDER BY pj.created_at DESC
                    LIMIT 1
                ) lj ON TRUE
                LEFT JOIN plagiarism_results pr ON pr.job_id = lj.job_id
                LEFT JOIN ai_assessment_results ar ON ar.job_id = lj.job_id
                LEFT JOIN combined_reports cr ON cr.job_id = lj.job_id
                """;

        String countSql = "SELECT COUNT(*) " + fromClause + where;
        Long totalObj = jdbcTemplate.queryForObject(countSql, params, Long.class);
        long totalElements = totalObj != null ? totalObj : 0L;

        params.addValue("limit", size);
        params.addValue("offset", (long) page * size);

        String selectSql = """
                SELECT d.document_id, d.owner_user_id, d.authorized_reviewer_id,
                       lj.job_id, cr.report_id, dm.document_title, dm.course_or_context_tag,
                       dm.declared_extension, d.validation_status, lj.job_status,
                       pr.overall_similarity_pct, pr.similarity_band,
                       ar.ai_likelihood_score, ar.likelihood_band,
                       d.uploaded_at, lj.completed_at AS analyzed_at
                """ + fromClause + where
                + " ORDER BY COALESCE(lj.completed_at, lj.created_at, d.uploaded_at) DESC, d.uploaded_at DESC LIMIT :limit OFFSET :offset";

        RowMapper<HistoryItemResponse> mapper = (rs, rowNum) -> {
            UUID ownerId = rs.getObject("owner_user_id", UUID.class);
            UUID reviewerId = rs.getObject("authorized_reviewer_id", UUID.class);
            String jobStatusStr = rs.getString("job_status");
            String simBandStr = rs.getString("similarity_band");
            String aiBandStr = rs.getString("likelihood_band");
            Timestamp analyzedTs = rs.getTimestamp("analyzed_at");
            return new HistoryItemResponse(
                    rs.getObject("document_id", UUID.class),
                    ownerId,
                    reviewerId,
                    reviewerId != null && reviewerId.equals(currentUserId) && !ownerId.equals(currentUserId),
                    rs.getObject("job_id", UUID.class),
                    rs.getObject("report_id", UUID.class),
                    rs.getString("document_title"),
                    rs.getString("course_or_context_tag"),
                    rs.getString("declared_extension"),
                    ValidationStatus.valueOf(rs.getString("validation_status")),
                    jobStatusStr != null ? JobStatus.valueOf(jobStatusStr) : null,
                    rs.getBigDecimal("overall_similarity_pct"),
                    simBandStr != null ? SimilarityBand.valueOf(simBandStr) : null,
                    rs.getBigDecimal("ai_likelihood_score"),
                    aiBandStr != null ? LikelihoodBand.valueOf(aiBandStr) : null,
                    rs.getTimestamp("uploaded_at").toInstant(),
                    analyzedTs != null ? analyzedTs.toInstant() : null
            );
        };

        List<HistoryItemResponse> content = jdbcTemplate.query(selectSql, params, mapper);
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
        return new PagedResponse<>(content, page, size, totalElements, totalPages);
    }
}

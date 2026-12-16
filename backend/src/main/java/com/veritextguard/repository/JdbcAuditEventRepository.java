package com.veritextguard.repository;

import com.veritextguard.dto.PagedResponse;
import com.veritextguard.entity.AuditEventEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Repository
public class JdbcAuditEventRepository implements AuditEventRepository {

    private static final RowMapper<AuditEventEntity> AUDIT_ROW_MAPPER = (rs, rowNum) -> new AuditEventEntity(
            rs.getObject("audit_event_id", UUID.class),
            rs.getTimestamp("occurred_at").toInstant(),
            rs.getObject("actor_user_id", UUID.class),
            rs.getString("actor_role"),
            rs.getString("action_type"),
            rs.getString("target_entity_type"),
            rs.getObject("target_entity_id", UUID.class),
            rs.getString("outcome"),
            rs.getString("client_context"),
            rs.getString("details_summary")
    );

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public JdbcAuditEventRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void save(AuditEventEntity event) {
        String sql = """
                INSERT INTO audit_events (
                    audit_event_id, occurred_at, actor_user_id, actor_role, action_type,
                    target_entity_type, target_entity_id, outcome, client_context, details_summary
                )
                VALUES (
                    :auditEventId, :occurredAt, :actorUserId, :actorRole, :actionType,
                    :targetEntityType, :targetEntityId, :outcome, :clientContext, :detailsSummary
                )
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("auditEventId", event.auditEventId())
                .addValue("occurredAt", Timestamp.from(event.occurredAt()))
                .addValue("actorUserId", event.actorUserId())
                .addValue("actorRole", event.actorRole())
                .addValue("actionType", event.actionType())
                .addValue("targetEntityType", event.targetEntityType())
                .addValue("targetEntityId", event.targetEntityId())
                .addValue("outcome", event.outcome())
                .addValue("clientContext", event.clientContext())
                .addValue("detailsSummary", event.detailsSummary());
        jdbcTemplate.update(sql, params);
    }

    @Override
    public PagedResponse<AuditEventEntity> findAuditEvents(
            String actionType,
            String outcome,
            UUID actorUserId,
            Instant fromDate,
            Instant toDate,
            int page,
            int size
    ) {
        List<String> predicates = new ArrayList<>();
        MapSqlParameterSource params = new MapSqlParameterSource();

        if (StringUtils.hasText(actionType)) {
            predicates.add("action_type = :actionType");
            params.addValue("actionType", actionType.trim().toUpperCase());
        }
        if (StringUtils.hasText(outcome)) {
            predicates.add("outcome = :outcome");
            params.addValue("outcome", outcome.trim().toUpperCase());
        }
        if (actorUserId != null) {
            predicates.add("actor_user_id = :actorUserId");
            params.addValue("actorUserId", actorUserId);
        }
        if (fromDate != null) {
            predicates.add("occurred_at >= :fromDate");
            params.addValue("fromDate", Timestamp.from(fromDate));
        }
        if (toDate != null) {
            predicates.add("occurred_at <= :toDate");
            params.addValue("toDate", Timestamp.from(toDate));
        }

        String whereClause = predicates.isEmpty() ? "" : " WHERE " + String.join(" AND ", predicates);

        String countSql = "SELECT COUNT(*) FROM audit_events" + whereClause;
        Long totalObj = jdbcTemplate.queryForObject(countSql, params, Long.class);
        long totalElements = totalObj != null ? totalObj : 0L;

        params.addValue("limit", size);
        params.addValue("offset", (long) page * size);

        String dataSql = """
                SELECT audit_event_id, occurred_at, actor_user_id, actor_role, action_type,
                       target_entity_type, target_entity_id, outcome, client_context, details_summary
                FROM audit_events
                """ + whereClause + " ORDER BY occurred_at DESC LIMIT :limit OFFSET :offset";

        List<AuditEventEntity> content = jdbcTemplate.query(dataSql, params, AUDIT_ROW_MAPPER);
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);

        return new PagedResponse<>(content, page, size, totalElements, totalPages);
    }
}

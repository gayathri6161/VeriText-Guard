package com.veritextguard.repository;

import com.veritextguard.dto.FeedbackResponse;
import com.veritextguard.entity.FeedbackCategory;
import com.veritextguard.entity.UserFeedbackEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.sql.Types;
import java.util.List;
import java.util.UUID;

@Repository
public class JdbcUserFeedbackRepository implements UserFeedbackRepository {

    private static final RowMapper<FeedbackResponse> MAPPER = (rs, rowNum) -> new FeedbackResponse(
            rs.getObject("feedback_id", UUID.class),
            rs.getObject("report_id", UUID.class),
            rs.getObject("submitted_by_user_id", UUID.class),
            rs.getString("submitted_by_name"),
            FeedbackCategory.valueOf(rs.getString("feedback_category")),
            rs.getString("comment_text"),
            rs.getTimestamp("created_at").toInstant()
    );

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public JdbcUserFeedbackRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public UserFeedbackEntity save(UserFeedbackEntity feedback) {
        String sql = """
                INSERT INTO user_feedback (
                    feedback_id, report_id, submitted_by_user_id,
                    feedback_category, comment_text, created_at
                )
                VALUES (
                    :feedbackId, :reportId, :submittedByUserId,
                    :feedbackCategory, :commentText, :createdAt
                )
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("feedbackId", feedback.feedbackId())
                .addValue("reportId", feedback.reportId())
                .addValue("submittedByUserId", feedback.submittedByUserId())
                .addValue("feedbackCategory", feedback.feedbackCategory().name())
                .addValue("commentText", feedback.commentText(), Types.VARCHAR)
                .addValue("createdAt", Timestamp.from(feedback.createdAt()));
        jdbcTemplate.update(sql, params);
        return feedback;
    }

    @Override
    public List<FeedbackResponse> findByReportId(UUID reportId) {
        String sql = """
                SELECT uf.feedback_id, uf.report_id, uf.submitted_by_user_id,
                       u.full_name AS submitted_by_name, uf.feedback_category,
                       uf.comment_text, uf.created_at
                FROM user_feedback uf
                INNER JOIN users u ON u.user_id = uf.submitted_by_user_id
                WHERE uf.report_id = :reportId
                ORDER BY uf.created_at DESC
                """;
        return jdbcTemplate.query(sql, new MapSqlParameterSource("reportId", reportId), MAPPER);
    }
}

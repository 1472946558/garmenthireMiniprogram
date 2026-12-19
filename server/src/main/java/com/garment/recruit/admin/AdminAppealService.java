package com.garment.recruit.admin;

import com.garment.recruit.post.PostValidityPolicy;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;

@Service
public class AdminAppealService {
    private final JdbcTemplate jdbc;
    private final AdminAuditService audit;

    public AdminAppealService(JdbcTemplate jdbc, AdminAuditService audit) {
        this.jdbc = jdbc;
        this.audit = audit;
    }

    public List<AppealView> list(String status) {
        String sql = """
                SELECT a.id,a.post_id,a.user_id,a.reason,a.evidence_json,a.status,a.handle_result,
                       a.created_at,a.handled_at,p.title,u.nickname,u.openid
                FROM post_appeals a
                JOIN posts p ON p.id=a.post_id
                JOIN users u ON u.id=a.user_id
                """;
        if (status == null || status.isBlank()) {
            sql += " ORDER BY a.id DESC LIMIT 100";
            return jdbc.query(sql, (rs, rowNum) -> map(rs));
        }
        sql += " WHERE a.status=? ORDER BY a.id DESC LIMIT 100";
        return jdbc.query(sql, (rs, rowNum) -> map(rs), status);
    }

    @Transactional
    public void resolve(long appealId, long adminId, boolean approved, String note) {
        List<AppealState> appeals = jdbc.query("SELECT post_id,status FROM post_appeals WHERE id=?",
                (rs, rowNum) -> new AppealState(rs.getLong("post_id"), rs.getString("status")), appealId);
        if (appeals.isEmpty()) throw new IllegalArgumentException("申诉不存在");
        AppealState appeal = appeals.get(0);
        if (!"PENDING".equals(appeal.status())) throw new IllegalArgumentException("申诉已处理");
        String status = approved ? "APPROVED" : "REJECTED";
        String result = note == null ? (approved ? "申诉通过" : "维持驳回") : note;
        jdbc.update("UPDATE post_appeals SET status=?,admin_id=?,handle_result=?,handled_at=CURRENT_TIMESTAMP WHERE id=?",
                status, adminId, result, appealId);
        Long revisionId = jdbc.query("SELECT id FROM post_revisions WHERE post_id=? ORDER BY id DESC LIMIT 1",
                rs -> rs.next() ? rs.getLong(1) : null, appeal.postId());
        if (approved) {
            String categoryCode = jdbc.queryForObject("SELECT c.code FROM posts p JOIN categories c ON c.id=p.category_id WHERE p.id=?", String.class, appeal.postId());
            Timestamp expireAt = PostValidityPolicy.expireAt(categoryCode);
            jdbc.update("UPDATE posts SET status='PUBLISHED',published_at=CURRENT_TIMESTAMP,refresh_at=CURRENT_TIMESTAMP,expire_at=?,published_revision_id=COALESCE(?,published_revision_id),pending_revision_id=NULL WHERE id=?",
                    expireAt, revisionId, appeal.postId());
            if (revisionId != null) {
                jdbc.update("UPDATE post_revisions SET review_status='APPROVED',review_reason=? WHERE id=?", result, revisionId);
            }
        } else {
            jdbc.update("UPDATE posts SET status='REJECTED' WHERE id=?", appeal.postId());
        }
        if (revisionId != null) {
            jdbc.update("INSERT INTO post_reviews(post_id,revision_id,admin_id,action_type,reason_code,note,created_at) VALUES (?,?,?,?,?,?,CURRENT_TIMESTAMP)",
                    appeal.postId(), revisionId, adminId, approved ? "APPEAL_APPROVE" : "APPEAL_REJECT", null, result);
        }
        audit.log(adminId, approved ? "APPEAL_APPROVE" : "APPEAL_REJECT", "POST", appeal.postId(), Map.of("appealId", appealId, "note", result));
    }

    private AppealView map(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new AppealView(
                rs.getLong("id"), rs.getLong("post_id"), rs.getLong("user_id"), rs.getString("title"),
                rs.getString("nickname"), rs.getString("openid"), rs.getString("reason"),
                rs.getString("evidence_json"), rs.getString("status"), rs.getString("handle_result"),
                rs.getTimestamp("created_at") == null ? null : rs.getTimestamp("created_at").toInstant().toString(),
                rs.getTimestamp("handled_at") == null ? null : rs.getTimestamp("handled_at").toInstant().toString());
    }

    public record AppealView(long id, long postId, long userId, String title, String nickname, String openid,
                             String reason, String evidenceJson, String status, String result,
                             String createdAt, String handledAt) {}
    private record AppealState(long postId, String status) {}
}

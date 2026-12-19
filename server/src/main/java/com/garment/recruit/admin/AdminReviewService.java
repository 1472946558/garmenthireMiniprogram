package com.garment.recruit.admin;

import com.garment.recruit.post.PostValidityPolicy;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;

@Service
public class AdminReviewService {
    private final JdbcTemplate jdbc;
    private final AdminAuditService audit;

    public AdminReviewService(JdbcTemplate jdbc, AdminAuditService audit) {
        this.jdbc = jdbc;
        this.audit = audit;
    }

    public Page pending(int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, pageSize));
        int offset = (safePage - 1) * safeSize;
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM posts WHERE status='PENDING'", Long.class);
        List<ReviewItem> list = jdbc.query("""
                SELECT p.id,p.title,p.content,c.name category_name,s.name site_name,
                       p.contact_name,p.contact_phone,p.user_id,u.nickname,u.openid,
                       p.created_at,p.status,COALESCE(r.images_json,'[]') images_json,
                       p.extra_data,r.review_reason,p.security_status
                FROM posts p
                JOIN categories c ON c.id=p.category_id
                JOIN sites s ON s.id=p.site_id
                JOIN users u ON u.id=p.user_id
                LEFT JOIN post_revisions r ON r.id=p.pending_revision_id
                WHERE p.status='PENDING'
                ORDER BY p.created_at ASC, p.id ASC
                LIMIT ? OFFSET ?
                """, (rs, rowNum) -> mapItem(rs), safeSize, offset);
        return new Page(list, total, safePage, safeSize, offset + list.size() < total);
    }

    public Detail detail(long postId) {
        List<ReviewItem> items = jdbc.query("""
                SELECT p.id,p.title,p.content,c.name category_name,s.name site_name,
                       p.contact_name,p.contact_phone,p.user_id,u.nickname,u.openid,
                       p.created_at,p.status,COALESCE(r.images_json,'[]') images_json,
                       p.extra_data,r.review_reason,p.security_status
                FROM posts p
                JOIN categories c ON c.id=p.category_id
                JOIN sites s ON s.id=p.site_id
                JOIN users u ON u.id=p.user_id
                LEFT JOIN post_revisions r ON r.id=COALESCE(p.pending_revision_id,p.published_revision_id)
                WHERE p.id=?
                """, (rs, rowNum) -> mapItem(rs), postId);
        if (items.isEmpty()) return null;
        List<ReviewRecord> reviews = jdbc.query("""
                SELECT r.id,r.action_type,r.reason_code,r.note,r.created_at,COALESCE(a.username,'系统') admin_name
                FROM post_reviews r
                LEFT JOIN admin_users a ON a.id=r.admin_id
                WHERE r.post_id=?
                ORDER BY r.id DESC
                LIMIT 20
                """, (rs, rowNum) -> new ReviewRecord(
                rs.getLong("id"), rs.getString("action_type"), rs.getString("reason_code"),
                rs.getString("note"), rs.getString("admin_name"), iso(rs.getTimestamp("created_at"))), postId);
        return new Detail(items.get(0), reviews);
    }

    @Transactional
    public BulkResult approveMachinePassed(long adminId) {
        Integer total = jdbc.queryForObject("SELECT COUNT(*) FROM posts WHERE status='PENDING' AND security_status='PASS'", Integer.class);
        var ids = jdbc.query("""
                SELECT p.id FROM posts p JOIN users u ON u.id=p.user_id
                WHERE p.status='PENDING' AND p.security_status='PASS'
                  AND (p.images_json IS NULL OR TRIM(p.images_json) IN ('', '[]'))
                  AND (p.video_url IS NULL OR TRIM(p.video_url)='')
                  AND u.phone IS NOT NULL AND TRIM(u.phone)<>''
                ORDER BY p.id
                """, (rs, n) -> rs.getLong(1));
        int approved = 0;
        for (Long id : ids) {
            try { approve(id, adminId, "管理员一键通过机器审核通过信息"); approved++; }
            catch (Exception ignored) { }
        }
        return new BulkResult(approved, Math.max(0, (total == null ? 0 : total) - approved));
    }

    @Transactional
    public void approve(long postId, long adminId, String note) {
        String security = jdbc.queryForObject("SELECT security_status FROM posts WHERE id=?", String.class, postId);
        if ("RISKY".equals(security)) throw new IllegalArgumentException("微信内容安全检测未通过，不能通过审核");
        Long revisionId = pendingRevision(postId);
        if (revisionId == null) throw new IllegalArgumentException("没有待审核版本");
        String categoryCode = jdbc.queryForObject("SELECT c.code FROM posts p JOIN categories c ON c.id=p.category_id WHERE p.id=?", String.class, postId);
        Timestamp expireAt = PostValidityPolicy.expireAt(categoryCode);
        int updated = jdbc.update("""
                UPDATE posts SET status='PUBLISHED',published_at=CURRENT_TIMESTAMP,refresh_at=CURRENT_TIMESTAMP,
                       expire_at=?,published_revision_id=?,pending_revision_id=NULL
                WHERE id=? AND status='PENDING'
                """, expireAt, revisionId, postId);
        if (updated == 0) throw new IllegalArgumentException("信息状态已变化，请刷新后重试");
        jdbc.update("UPDATE post_revisions SET review_status='APPROVED',review_reason=? WHERE id=?", note == null ? "" : note, revisionId);
        insertReview(postId, revisionId, adminId, "APPROVE", null, note);
        audit.log(adminId, "REVIEW_APPROVE", "POST", postId, Map.of("note", note == null ? "" : note));
    }

    @Transactional
    public void reject(long postId, long adminId, String reasonCode, String note) {
        ReviewReasons.Reason reason = ReviewReasons.find(reasonCode)
                .orElseThrow(() -> new IllegalArgumentException("无效的驳回理由"));
        Long revisionId = pendingRevision(postId);
        if (revisionId == null) throw new IllegalArgumentException("没有待审核版本");
        String reasonText = reason.code() + " " + reason.label() + (note == null || note.isBlank() ? "" : "：" + note);
        Long publishedRevision = publishedRevision(postId);
        String nextStatus = publishedRevision == null ? "REJECTED" : "PUBLISHED";
        int updated = jdbc.update("UPDATE posts SET status=?,pending_revision_id=NULL WHERE id=? AND status='PENDING'", nextStatus, postId);
        if (updated == 0) throw new IllegalArgumentException("信息状态已变化，请刷新后重试");
        jdbc.update("UPDATE post_revisions SET review_status='REJECTED',review_reason=? WHERE id=?", reasonText, revisionId);
        insertReview(postId, revisionId, adminId, "REJECT", reason.code(), note);
        audit.log(adminId, "REVIEW_REJECT", "POST", postId, Map.of("reasonCode", reason.code(), "note", note == null ? "" : note));
    }

    public long pendingCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM posts WHERE status='PENDING'", Long.class);
    }

    private Long pendingRevision(long postId) {
        List<Long> values = jdbc.query("SELECT pending_revision_id FROM posts WHERE id=?",
                (rs, rowNum) -> rs.getObject(1) == null ? null : rs.getLong(1), postId);
        return values.isEmpty() ? null : values.get(0);
    }

    private Long publishedRevision(long postId) {
        List<Long> values = jdbc.query("SELECT published_revision_id FROM posts WHERE id=?",
                (rs, rowNum) -> rs.getObject(1) == null ? null : rs.getLong(1), postId);
        return values.isEmpty() ? null : values.get(0);
    }

    private void insertReview(long postId, Long revisionId, long adminId, String action, String reasonCode, String note) {
        jdbc.update("INSERT INTO post_reviews(post_id,revision_id,admin_id,action_type,reason_code,note,created_at) VALUES (?,?,?,?,?,?,CURRENT_TIMESTAMP)",
                postId, revisionId, adminId, action, reasonCode, note);
    }

    private ReviewItem mapItem(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new ReviewItem(
                rs.getLong("id"), rs.getString("title"), rs.getString("content"),
                rs.getString("category_name"), rs.getString("site_name"),
                rs.getString("contact_name"), rs.getString("contact_phone"),
                rs.getLong("user_id"), rs.getString("nickname"), rs.getString("openid"),
                iso(rs.getTimestamp("created_at")), rs.getString("status"),
                rs.getString("images_json"), rs.getString("extra_data"), rs.getString("review_reason"),
                rs.getString("security_status"));
    }

    private static String iso(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant().toString();
    }

    public record ReviewItem(long id, String title, String content, String categoryName, String siteName,
                             String contactName, String contactPhone, long userId, String nickname, String openid,
                             String createdAt, String status, String imagesJson, String extraData, String reviewReason,
                             String securityStatus) {}
    public record ReviewRecord(long id, String actionType, String reasonCode, String note, String adminName, String createdAt) {}
    public record Detail(ReviewItem item, List<ReviewRecord> reviews) {}
    public record Page(List<ReviewItem> list, long total, int page, int pageSize, boolean hasMore) {}

    public record BulkResult(int approved, int skipped) {}
}

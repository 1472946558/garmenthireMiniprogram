package com.garment.recruit.merchant;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.garment.recruit.common.JsonDetails;
import com.garment.recruit.pin.PinService;
import com.garment.recruit.post.PostValidityPolicy;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.util.List;

@Service
public class MerchantService {
    private final JdbcTemplate jdbc;
    private final PinService pinService;

    public MerchantService(JdbcTemplate jdbc, PinService pinService) {
        this.jdbc = jdbc;
        this.pinService = pinService;
    }

    public MerchantIdentity requireMerchant(long userId) {
        String phone = jdbc.queryForObject("SELECT phone FROM users WHERE id=?", String.class, userId);
        List<MerchantIdentity> rows = jdbc.query(
                "SELECT phone,name,role FROM merchant_accounts WHERE phone=? AND enabled=TRUE",
                (rs, rowNum) -> new MerchantIdentity(rs.getString("phone"), rs.getString("name"), rs.getString("role")), phone);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "非商家账号");
        return rows.get(0);
    }

    public List<MerchantPost> posts(long userId, String status, String keyword) {
        requireMerchant(userId);
        StringBuilder sql = new StringBuilder("""
                SELECT p.id,p.user_id,p.title,p.content,p.contact_name,p.contact_phone,p.address_text,p.status,
                       p.security_status,p.images_json,p.video_url,p.extra_data,p.created_at,p.published_at,p.expire_at,
                       EXISTS (SELECT 1 FROM pin_entitlements pe WHERE pe.post_id=p.id AND pe.status='ACTIVE' AND pe.cancelled_at IS NULL AND pe.start_at<=CURRENT_TIMESTAMP AND pe.end_at>CURRENT_TIMESTAMP) is_pinned,
                       c.name category_name,s.name site_name
                FROM posts p JOIN categories c ON c.id=p.category_id JOIN sites s ON s.id=p.site_id
                WHERE p.status<>'DELETED'
                """);
        List<Object> args = new java.util.ArrayList<>();
        if (status != null && !status.isBlank()) { sql.append(" AND p.status=? "); args.add(status); }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (p.title LIKE ? OR p.content LIKE ? OR COALESCE(p.contact_phone,'') LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            args.add(like); args.add(like); args.add(like);
        }
        sql.append(" ORDER BY CASE WHEN p.status='PENDING' THEN 0 ELSE 1 END, p.id DESC LIMIT 200");
        return jdbc.query(sql.toString(), (rs, rowNum) -> new MerchantPost(
                rs.getLong("id"), rs.getLong("user_id"), rs.getString("title"), rs.getString("content"),
                rs.getString("contact_name"), rs.getString("contact_phone"), rs.getString("address_text"),
                rs.getString("status"), rs.getString("security_status"), rs.getString("images_json"), rs.getString("video_url"),
                rs.getString("extra_data"), rs.getString("category_name"), rs.getString("site_name"), rs.getBoolean("is_pinned"),
                iso(rs.getTimestamp("created_at")), iso(rs.getTimestamp("published_at")), iso(rs.getTimestamp("expire_at"))), args.toArray());
    }

    @Transactional
    public BulkResult approveMachinePassed(long userId) {
        requireMerchant(userId);
        Integer total = jdbc.queryForObject("SELECT COUNT(*) FROM posts WHERE status='PENDING' AND security_status='PASS'", Integer.class);
        List<Long> ids = jdbc.query("""
                SELECT p.id FROM posts p JOIN users u ON u.id=p.user_id
                WHERE p.status='PENDING' AND p.security_status='PASS'
                  AND (p.images_json IS NULL OR TRIM(p.images_json) IN ('', '[]'))
                  AND (p.video_url IS NULL OR TRIM(p.video_url)='')
                  AND u.phone IS NOT NULL AND TRIM(u.phone)<>''
                ORDER BY p.id
                """, (rs, n) -> rs.getLong(1));
        int approved = 0;
        for (Long id : ids) {
            try { approve(id, userId, "老板一键通过机器审核通过信息"); approved++; }
            catch (Exception ignored) { }
        }
        return new BulkResult(approved, Math.max(0, (total == null ? 0 : total) - approved));
    }

    @Transactional
    public void pin(long postId, long userId, int days) {
        requireMerchant(userId);
        pinService.freePin(postId, days, userId);
    }

    @Transactional
    public void cancelPin(long postId, long userId) {
        requireMerchant(userId);
        pinService.cancelFree(postId, userId, "商家取消置顶");
    }

    @Transactional
    public void refresh(long postId, long userId) {
        requireMerchant(userId);
        pinService.refreshPost(postId, userId);
    }

    @Transactional
    public void approve(long postId, long userId, String note) {
        requireMerchant(userId);
        String security = jdbc.queryForObject("SELECT security_status FROM posts WHERE id=?", String.class, postId);
        if ("RISKY".equals(security)) throw new IllegalArgumentException("内容安全检测未通过，不能通过审核");
        Long revision = jdbc.query("SELECT pending_revision_id FROM posts WHERE id=? AND status='PENDING'",
                rs -> rs.next() ? rs.getLong(1) : null, postId);
        if (revision == null) throw new IllegalArgumentException("没有待审核信息");
        String categoryCode = jdbc.queryForObject("SELECT c.code FROM posts p JOIN categories c ON c.id=p.category_id WHERE p.id=?", String.class, postId);
        Timestamp expireAt = PostValidityPolicy.expireAt(categoryCode);
        jdbc.update("""
                UPDATE posts SET status='PUBLISHED',published_at=CURRENT_TIMESTAMP,refresh_at=CURRENT_TIMESTAMP,
                       expire_at=?,published_revision_id=?,pending_revision_id=NULL WHERE id=? AND status='PENDING'
                """, expireAt, revision, postId);
        jdbc.update("UPDATE post_revisions SET review_status='APPROVED',review_reason=? WHERE id=?",
                note == null || note.isBlank() ? "商家审核通过" : note, revision);
        audit(userId, "MERCHANT_APPROVE", postId, "商家审核通过");
    }

    @Transactional
    public void reject(long postId, long userId, String reason) {
        requireMerchant(userId);
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("请填写驳回原因");
        Long revision = jdbc.query("SELECT pending_revision_id FROM posts WHERE id=? AND status='PENDING'",
                rs -> rs.next() ? rs.getLong(1) : null, postId);
        if (revision == null) throw new IllegalArgumentException("没有待审核信息");
        jdbc.update("UPDATE posts SET status='REJECTED',pending_revision_id=NULL WHERE id=? AND status='PENDING'", postId);
        jdbc.update("UPDATE post_revisions SET review_status='REJECTED',review_reason=? WHERE id=?", reason, revision);
        audit(userId, "MERCHANT_REJECT", postId, reason);
    }

    @Transactional
    public void offline(long postId, long userId, String reason) {
        requireMerchant(userId);
        jdbc.update("UPDATE posts SET status='OFFLINE' WHERE id=? AND status<>'DELETED'", postId);
        jdbc.update("UPDATE pin_entitlements SET status='CANCELLED',cancelled_at=CURRENT_TIMESTAMP,cancel_reason=? WHERE post_id=? AND status='ACTIVE'",
                reason == null || reason.isBlank() ? "商家下架" : reason, postId);
        audit(userId, "MERCHANT_OFFLINE", postId, reason == null ? "商家下架" : reason);
    }

    @Transactional
    public void delete(long postId, long userId) {
        requireMerchant(userId);
        int changed = jdbc.update("UPDATE posts SET status='DELETED',pending_revision_id=NULL WHERE id=? AND status<>'DELETED'", postId);
        if (changed == 0) throw new IllegalArgumentException("信息不存在或已删除");
        jdbc.update("UPDATE pin_entitlements SET status='CANCELLED',cancelled_at=CURRENT_TIMESTAMP,cancel_reason='商家删除' WHERE post_id=? AND status='ACTIVE'", postId);
        audit(userId, "MERCHANT_DELETE", postId, "商家删除");
    }

    private void audit(long userId, String action, long postId, String note) {
        jdbc.update("INSERT INTO audit_logs(actor_id,action,target_type,target_id,detail,created_at) VALUES (?,?, 'POST', ?, ?, CURRENT_TIMESTAMP)",
                userId, action, postId, JsonDetails.note(note));
    }

    private static String iso(Timestamp timestamp) { return timestamp == null ? null : timestamp.toInstant().toString(); }

    public record BulkResult(int approved, int skipped) {}
    public record MerchantIdentity(String phone, String name, String role) {}
    public record MerchantPost(long id, long userId, String title, String content, String contactName, String contactPhone,
                               String addressText, String status, String securityStatus, String imagesJson, String videoUrl,
                               String extraData, String categoryName, String siteName, @JsonProperty("isPinned") boolean isPinned, String createdAt, String publishedAt, String expireAt) {}
}

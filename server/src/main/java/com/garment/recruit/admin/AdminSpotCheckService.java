package com.garment.recruit.admin;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class AdminSpotCheckService {
    private final JdbcTemplate jdbc;
    private final AdminAuditService audit;

    public AdminSpotCheckService(JdbcTemplate jdbc, AdminAuditService audit) {
        this.jdbc = jdbc;
        this.audit = audit;
    }

    public List<SpotCandidate> candidates(int limit) {
        int safeLimit = Math.min(20, Math.max(1, limit));
        return jdbc.query("""
                SELECT p.id,p.title,c.name category_name,s.name site_name,p.contact_name,p.contact_phone,
                       p.published_at,p.refresh_at
                FROM posts p
                JOIN categories c ON c.id=p.category_id
                JOIN sites s ON s.id=p.site_id
                WHERE p.status='PUBLISHED'
                ORDER BY RAND()
                LIMIT ?
                """, (rs, rowNum) -> new SpotCandidate(
                rs.getLong("id"), rs.getString("title"), rs.getString("category_name"), rs.getString("site_name"),
                rs.getString("contact_name"), rs.getString("contact_phone"),
                rs.getTimestamp("published_at") == null ? null : rs.getTimestamp("published_at").toInstant().toString(),
                rs.getTimestamp("refresh_at") == null ? null : rs.getTimestamp("refresh_at").toInstant().toString()), safeLimit);
    }

    @Transactional
    public void mark(long postId, long adminId, String result, String note) {
        String safeResult = "PASS".equalsIgnoreCase(result) ? "PASS" : "FAIL";
        List<String> statuses = jdbc.query("SELECT status FROM posts WHERE id=?", (rs, rowNum) -> rs.getString(1), postId);
        if (statuses.isEmpty()) throw new IllegalArgumentException("信息不存在");
        jdbc.update("INSERT INTO post_spot_checks(post_id,admin_id,check_result,note,created_at) VALUES (?,?,?,?,CURRENT_TIMESTAMP)",
                postId, adminId, safeResult, note);
        if ("FAIL".equals(safeResult)) {
            jdbc.update("UPDATE posts SET status='OFFLINE' WHERE id=?", postId);
            jdbc.update("UPDATE pin_entitlements SET status='CANCELLED',cancelled_at=CURRENT_TIMESTAMP,cancel_reason=? WHERE post_id=? AND status='ACTIVE'",
                    "抽查不合格下架", postId);
        }
        audit.log(adminId, "SPOT_CHECK_" + safeResult, "POST", postId, Map.of("note", note == null ? "" : note));
    }

    public List<SpotHistory> history(int limit) {
        int safeLimit = Math.min(100, Math.max(1, limit));
        return jdbc.query("""
                SELECT sc.id,sc.post_id,p.title,sc.check_result,sc.note,sc.created_at,COALESCE(a.username,'系统') admin_name
                FROM post_spot_checks sc
                JOIN posts p ON p.id=sc.post_id
                LEFT JOIN admin_users a ON a.id=sc.admin_id
                ORDER BY sc.id DESC LIMIT ?
                """, (rs, rowNum) -> new SpotHistory(
                rs.getLong("id"), rs.getLong("post_id"), rs.getString("title"), rs.getString("check_result"),
                rs.getString("note"), rs.getString("admin_name"),
                rs.getTimestamp("created_at") == null ? null : rs.getTimestamp("created_at").toInstant().toString()), safeLimit);
    }

    public record SpotCandidate(long id, String title, String categoryName, String siteName,
                                String contactName, String contactPhone, String publishedAt, String refreshAt) {}
    public record SpotHistory(long id, long postId, String title, String result, String note, String adminName, String createdAt) {}
}

package com.garment.recruit.admin;

import com.garment.recruit.auth.AuthContext;
import com.garment.recruit.common.ApiResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminDashboardController {
    private final JdbcTemplate jdbc;

    public AdminDashboardController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/stats")
    public ApiResponse<Stats> stats() {
        AuthContext.requireAdmin();
        return ApiResponse.ok(new Stats(
                count("SELECT COUNT(*) FROM posts WHERE status='PENDING'"),
                count("SELECT COUNT(*) FROM post_appeals WHERE status='PENDING'"),
                count("SELECT COUNT(*) FROM reports WHERE status='PENDING'"),
                count("SELECT COUNT(*) FROM posts WHERE status='PUBLISHED' AND published_at >= CURRENT_DATE"),
                count("SELECT COUNT(*) FROM users"),
                count("SELECT COUNT(*) FROM post_spot_checks WHERE check_result='FAIL' AND created_at >= CURRENT_DATE"),
                count("SELECT COUNT(*) FROM pin_entitlements WHERE status='ACTIVE' AND end_at > CURRENT_TIMESTAMP")
        ));
    }

    @GetMapping("/audit-logs")
    public ApiResponse<List<AuditView>> auditLogs() {
        AuthContext.requireAdmin();
        List<AuditView> logs = jdbc.query("""
                SELECT l.id,l.actor_id,l.action,l.target_type,l.target_id,l.created_at,
                       COALESCE(a.username,'用户') actor_name
                FROM audit_logs l
                LEFT JOIN admin_users a ON a.id=l.actor_id
                ORDER BY l.id DESC LIMIT 50
                """, (rs, rowNum) -> new AuditView(
                rs.getLong("id"), rs.getLong("actor_id"), rs.getString("actor_name"), rs.getString("action"),
                rs.getString("target_type"), rs.getLong("target_id"),
                rs.getTimestamp("created_at") == null ? null : rs.getTimestamp("created_at").toInstant().toString()));
        return ApiResponse.ok(logs);
    }

    private long count(String sql) {
        Long value = jdbc.queryForObject(sql, Long.class);
        return value == null ? 0 : value;
    }

    public record Stats(long pendingReviews, long pendingAppeals, long pendingReports, long publishedToday,
                        long users, long spotCheckFailsToday, long activePins) {}
    public record AuditView(long id, long actorId, String actorName, String action, String targetType, long targetId, String createdAt) {}
}

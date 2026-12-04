package com.garment.recruit.admin;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class AdminReportService {
    private final JdbcTemplate jdbc;
    private final AdminAuditService audit;

    public AdminReportService(JdbcTemplate jdbc, AdminAuditService audit) {
        this.jdbc = jdbc;
        this.audit = audit;
    }

    public List<ReportView> list(String status) {
        String base = """
                SELECT r.id,r.post_id,r.reason,r.description,r.status,r.created_at,r.handled_at,r.handle_result,
                       p.title,u.nickname,u.openid
                FROM reports r
                JOIN posts p ON p.id=r.post_id
                JOIN users u ON u.id=r.user_id
                """;
        if (status == null || status.isBlank()) {
            return jdbc.query(base + " ORDER BY r.id DESC LIMIT 100", (rs, rowNum) -> map(rs));
        }
        return jdbc.query(base + " WHERE r.status=? ORDER BY r.id DESC LIMIT 100", (rs, rowNum) -> map(rs), status);
    }

    @Transactional
    public void resolve(long reportId, long adminId, String action, String note) {
        if (action == null || (!action.equals("OFFLINE") && !action.equals("DISMISS"))) {
            throw new IllegalArgumentException("处理动作必须是 OFFLINE 或 DISMISS");
        }
        List<ReportState> reports = jdbc.query("SELECT post_id,status FROM reports WHERE id=?",
                (rs, rowNum) -> new ReportState(rs.getLong("post_id"), rs.getString("status")), reportId);
        if (reports.isEmpty()) throw new IllegalArgumentException("举报不存在");
        ReportState report = reports.get(0);
        String result = note == null || note.isBlank() ? (action.equals("OFFLINE") ? "核实违规，已下架" : "未发现违规，驳回举报") : note;
        String status = action.equals("OFFLINE") ? "HANDLED" : "REJECTED";
        jdbc.update("UPDATE reports SET status=?,handled_by=?,handle_result=?,handled_at=CURRENT_TIMESTAMP WHERE id=?",
                status, adminId, result, reportId);
        if (action.equals("OFFLINE")) {
            jdbc.update("UPDATE posts SET status='OFFLINE' WHERE id=?", report.postId());
            jdbc.update("UPDATE pin_entitlements SET status='CANCELLED',cancelled_at=CURRENT_TIMESTAMP,cancel_reason=? WHERE post_id=? AND status='ACTIVE'",
                    "举报核实下架", report.postId());
        }
        audit.log(adminId, action.equals("OFFLINE") ? "REPORT_OFFLINE" : "REPORT_DISMISS", "POST", report.postId(),
                Map.of("reportId", reportId, "note", result));
    }

    private ReportView map(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new ReportView(
                rs.getLong("id"), rs.getLong("post_id"), rs.getString("title"), rs.getString("nickname"),
                rs.getString("openid"), rs.getString("reason"), rs.getString("description"), rs.getString("status"),
                rs.getString("handle_result"),
                rs.getTimestamp("created_at") == null ? null : rs.getTimestamp("created_at").toInstant().toString(),
                rs.getTimestamp("handled_at") == null ? null : rs.getTimestamp("handled_at").toInstant().toString());
    }

    public record ReportView(long id, long postId, String title, String nickname, String openid,
                             String reason, String description, String status, String result,
                             String createdAt, String handledAt) {}
    private record ReportState(long postId, String status) {}
}

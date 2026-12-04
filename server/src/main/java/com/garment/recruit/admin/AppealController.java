package com.garment.recruit.admin;

import com.garment.recruit.auth.AuthContext;
import com.garment.recruit.auth.AuthException;
import com.garment.recruit.common.ApiResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.web.bind.annotation.*;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class AppealController {
    private final JdbcTemplate jdbc;
    private final AdminAuditService audit;

    public AppealController(JdbcTemplate jdbc, AdminAuditService audit) {
        this.jdbc = jdbc;
        this.audit = audit;
    }

    @PostMapping("/appeals")
    public ApiResponse<AppealResult> create(@RequestBody CreateAppeal request) {
        long userId = AuthContext.requireUserId();
        if (request == null || request.postId() <= 0 || request.reason() == null || request.reason().isBlank()) {
            throw new IllegalArgumentException("请填写申诉理由");
        }
        List<PostState> posts = jdbc.query("SELECT user_id,status FROM posts WHERE id=?",
                (rs, rowNum) -> new PostState(rs.getLong("user_id"), rs.getString("status")), request.postId());
        if (posts.isEmpty()) throw new IllegalArgumentException("信息不存在");
        PostState post = posts.get(0);
        if (post.userId() != userId) throw AuthException.forbidden("只能申诉本人发布的信息");
        if (!"REJECTED".equals(post.status())) throw new IllegalArgumentException("只有已驳回的信息可以申诉");
        Integer pending = jdbc.queryForObject("SELECT COUNT(*) FROM post_appeals WHERE post_id=? AND status='PENDING'", Integer.class, request.postId());
        if (pending != null && pending > 0) throw new IllegalArgumentException("该信息已有待处理申诉");
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO post_appeals(post_id,user_id,reason,evidence_json,status,created_at) VALUES (?,?,?,?,'PENDING',CURRENT_TIMESTAMP)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, request.postId());
            ps.setLong(2, userId);
            ps.setString(3, request.reason().trim());
            ps.setString(4, request.evidenceJson() == null ? "[]" : request.evidenceJson());
            return ps;
        }, keyHolder);
        long appealId = com.garment.recruit.common.DbKeys.requireId(keyHolder);
        jdbc.update("UPDATE posts SET status='APPEALING' WHERE id=? AND status='REJECTED'", request.postId());
        audit.log(userId, "APPEAL_CREATE", "POST", request.postId(), java.util.Map.of("appealId", appealId));
        return ApiResponse.ok(new AppealResult(String.valueOf(appealId), "PENDING"));
    }

    @GetMapping("/me/appeals")
    public ApiResponse<List<MyAppeal>> mine() {
        long userId = AuthContext.requireUserId();
        List<MyAppeal> list = jdbc.query("""
                SELECT a.id,a.post_id,a.reason,a.status,a.handle_result,a.created_at,a.handled_at,p.title
                FROM post_appeals a JOIN posts p ON p.id=a.post_id
                WHERE a.user_id=? ORDER BY a.id DESC LIMIT 50
                """, (rs, rowNum) -> new MyAppeal(
                rs.getLong("id"), rs.getLong("post_id"), rs.getString("title"), rs.getString("reason"),
                rs.getString("status"), rs.getString("handle_result"),
                rs.getTimestamp("created_at") == null ? null : rs.getTimestamp("created_at").toInstant().toString(),
                rs.getTimestamp("handled_at") == null ? null : rs.getTimestamp("handled_at").toInstant().toString()), userId);
        return ApiResponse.ok(list);
    }

    public record CreateAppeal(long postId, String reason, String evidenceJson) {}
    public record AppealResult(String appealId, String status) {}
    public record MyAppeal(long id, long postId, String title, String reason, String status, String result, String createdAt, String handledAt) {}
    private record PostState(long userId, String status) {}
}

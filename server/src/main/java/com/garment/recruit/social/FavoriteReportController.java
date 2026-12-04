package com.garment.recruit.social;

import com.garment.recruit.common.DbKeys;

import com.garment.recruit.auth.AuthContext;
import com.garment.recruit.common.ApiResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import java.sql.PreparedStatement;
import java.sql.Statement;

@RestController
@RequestMapping("/api/v1")
public class FavoriteReportController {
    private final JdbcTemplate jdbc;
    public FavoriteReportController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @PostMapping("/favorites")
    @Transactional
    public ApiResponse<FavoriteResult> favorite(@RequestBody FavoriteRequest request) {
        long userId = AuthContext.requireUserId();
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM favorites WHERE user_id=? AND post_id=?", Integer.class, userId, request.postId());
        if (exists == null || exists == 0) jdbc.update("INSERT INTO favorites(user_id,post_id,created_at) VALUES (?,?,CURRENT_TIMESTAMP)", userId, request.postId());
        return ApiResponse.ok(new FavoriteResult(String.valueOf(request.postId()), true));
    }

    @DeleteMapping("/favorites/{postId}")
    @Transactional
    public ApiResponse<FavoriteResult> unfavorite(@PathVariable long postId) {
        long userId = AuthContext.requireUserId();
        jdbc.update("DELETE FROM favorites WHERE user_id=? AND post_id=?", userId, postId);
        return ApiResponse.ok(new FavoriteResult(String.valueOf(postId), false));
    }

    @PostMapping("/reports")
    @Transactional
    public ApiResponse<ReportResult> report(@RequestBody ReportRequest request) {
        long userId = AuthContext.requireUserId();
        if (request.clientRequestId() != null) {
            Long previous = jdbc.query("SELECT id FROM reports WHERE user_id=? AND client_request_id=?", rs -> rs.next() ? rs.getLong(1) : null, userId, request.clientRequestId());
            if (previous != null) return ApiResponse.ok(new ReportResult(String.valueOf(previous), "DUPLICATE"));
        }
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("INSERT INTO reports(post_id,user_id,reason,description,status,client_request_id,created_at) VALUES (?,?,?,?,?,?,CURRENT_TIMESTAMP)", Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, request.postId()); ps.setLong(2, userId); ps.setString(3, request.reason()); ps.setString(4, request.description()); ps.setString(5, "PENDING"); ps.setString(6, request.clientRequestId()); return ps;
        }, keyHolder);
        Long id = DbKeys.requireId(keyHolder);
        return ApiResponse.ok(new ReportResult(String.valueOf(id), "PENDING"));
    }

    public record FavoriteRequest(Long userId, long postId) {}
    public record FavoriteResult(String postId, boolean favorited) {}
    public record ReportRequest(Long userId, long postId, String reason, String description, String clientRequestId) {}
    public record ReportResult(String reportId, String status) {}
}

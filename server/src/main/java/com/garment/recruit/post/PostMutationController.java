package com.garment.recruit.post;

import com.garment.recruit.common.ApiResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.sql.PreparedStatement;
import java.sql.Statement;

@RestController
@RequestMapping("/api/v1")
public class PostMutationController {
    private final JdbcTemplate jdbc;

    public PostMutationController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @PostMapping("/posts")
    @Transactional
    public ApiResponse<PostMutation> create(@RequestBody CreatePost request) {
        long userId = request.userId() == null ? 1L : request.userId();
        requireEnabled("SELECT COUNT(*) FROM sites WHERE id=? AND enabled=TRUE", request.siteId(), "站点不存在或已停用");
        requireEnabled("SELECT COUNT(*) FROM categories WHERE id=? AND enabled=TRUE", request.categoryId(), "分类不存在或已停用");
        long postId = jdbc.queryForObject("SELECT COALESCE(MAX(id),1000)+1 FROM posts", Long.class);
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("INSERT INTO posts(id,user_id,category_id,site_id,title,content,extra_data,contact_name,contact_phone,address_text,status,is_pinned,published_at,created_at,refresh_at) VALUES (?,?,?,?,?,?,?,?,?,?,'PENDING',FALSE,NULL,CURRENT_TIMESTAMP,NULL)", Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, postId); ps.setLong(2, userId); ps.setLong(3, request.categoryId()); ps.setLong(4, request.siteId());
            ps.setString(5, request.title()); ps.setString(6, request.content()); ps.setString(7, request.extraData() == null ? "{}" : request.extraData());
            ps.setString(8, request.contactName()); ps.setString(9, request.contactPhone()); ps.setString(10, request.addressText());
            return ps;
        }, keyHolder);
        jdbc.update("INSERT INTO post_revisions(post_id,user_id,site_id,category_id,title,content,address_text,contact_name,contact_phone,images_json,review_status,created_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP)",
                postId, userId, request.siteId(), request.categoryId(), request.title(), request.content(), request.addressText(), request.contactName(), request.contactPhone(), request.imagesJson() == null ? "[]" : request.imagesJson(), "PENDING");
        Long revisionId = jdbc.queryForObject("SELECT MAX(id) FROM post_revisions WHERE post_id=?", Long.class, postId);
        jdbc.update("UPDATE posts SET pending_revision_id=? WHERE id=?", revisionId, postId);
        return ApiResponse.ok(new PostMutation(String.valueOf(postId), "PENDING"));
    }

    @PostMapping("/admin/posts/{id}/review")
    @Transactional
    public ApiResponse<PostMutation> review(@PathVariable long id, @RequestBody ReviewRequest request) {
        Long pendingRevision = jdbc.queryForObject("SELECT pending_revision_id FROM posts WHERE id=?", Long.class, id);
        if (pendingRevision == null) throw new IllegalArgumentException("没有待审核版本");
        if (Boolean.TRUE.equals(request.approved())) {
            jdbc.update("UPDATE posts SET status='PUBLISHED',published_at=CURRENT_TIMESTAMP,refresh_at=CURRENT_TIMESTAMP,published_revision_id=?,pending_revision_id=NULL WHERE id=?", pendingRevision, id);
            jdbc.update("UPDATE post_revisions SET review_status='APPROVED',review_reason=? WHERE id=?", request.reason(), pendingRevision);
        } else {
            jdbc.update("UPDATE posts SET status='REJECTED',pending_revision_id=NULL WHERE id=?", id);
            jdbc.update("UPDATE post_revisions SET review_status='REJECTED',review_reason=? WHERE id=?", request.reason(), pendingRevision);
        }
        jdbc.update("INSERT INTO audit_logs(actor_id,action,target_type,target_id,detail,created_at) VALUES (1,?,?,?,?,CURRENT_TIMESTAMP)", Boolean.TRUE.equals(request.approved()) ? "REVIEW_APPROVE" : "REVIEW_REJECT", "POST", id, request.reason() == null ? "" : request.reason());
        return ApiResponse.ok(new PostMutation(String.valueOf(id), Boolean.TRUE.equals(request.approved()) ? "PUBLISHED" : "REJECTED"));
    }

    @PostMapping("/admin/posts/{id}/offline")
    @Transactional
    public ApiResponse<PostMutation> offline(@PathVariable long id, @RequestBody(required = false) ReasonRequest request) {
        jdbc.update("UPDATE posts SET status='OFFLINE' WHERE id=?", id);
        jdbc.update("UPDATE pin_entitlements SET status='CANCELLED',cancelled_at=CURRENT_TIMESTAMP,cancel_reason=? WHERE post_id=? AND status='ACTIVE'", request == null ? "管理员下架" : request.reason(), id);
        jdbc.update("INSERT INTO audit_logs(actor_id,action,target_type,target_id,detail,created_at) VALUES (1,'POST_OFFLINE','POST',?,?,CURRENT_TIMESTAMP)", id, request == null ? "管理员下架" : request.reason());
        return ApiResponse.ok(new PostMutation(String.valueOf(id), "OFFLINE"));
    }

    private void requireEnabled(String sql, long value, String message) {
        if (jdbc.queryForObject(sql, Integer.class, value) == 0) throw new IllegalArgumentException(message);
    }

    public record CreatePost(Long userId, long siteId, long categoryId, String title, String content, String addressText, String contactName, String contactPhone, String imagesJson, String extraData) {}
    public record ReviewRequest(Boolean approved, String reason) {}
    public record ReasonRequest(String reason) {}
    public record PostMutation(String postId, String status) {}
}

package com.garment.recruit.post;

import com.garment.recruit.auth.AuthContext;
import com.garment.recruit.common.ApiResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class MePostController {
    private final JdbcTemplate jdbc;

    public MePostController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/me/posts")
    public ApiResponse<List<MyPost>> myPosts() {
        long userId = AuthContext.requireUserId();
        List<MyPost> posts = jdbc.query("""
                SELECT p.id,p.title,p.content,p.content_format,p.status,p.created_at,p.published_at,p.expire_at,c.name category_name,s.name site_name,
                       (SELECT MAX(pe.end_at) FROM pin_entitlements pe
                        WHERE pe.post_id=p.id AND pe.status='ACTIVE' AND pe.end_at>CURRENT_TIMESTAMP) pin_end_at,
                       (SELECT pr.review_reason FROM post_revisions pr
                        WHERE pr.post_id=p.id AND pr.review_status='REJECTED'
                        ORDER BY pr.id DESC LIMIT 1) reject_reason
                FROM posts p
                JOIN categories c ON c.id=p.category_id
                JOIN sites s ON s.id=p.site_id
                WHERE p.user_id=? AND p.status<>'DELETED'
                ORDER BY p.id DESC LIMIT 100
                """, (rs, rowNum) -> new MyPost(
                rs.getLong("id"), rs.getString("title"), PostFeedService.plainContent(rs.getString("content"), rs.getString("content_format")), rs.getString("status"), rs.getString("category_name"), rs.getString("site_name"),
                rs.getTimestamp("created_at") == null ? null : rs.getTimestamp("created_at").toInstant().toString(),
                rs.getTimestamp("published_at") == null ? null : rs.getTimestamp("published_at").toInstant().toString(),
                rs.getTimestamp("expire_at") == null ? null : rs.getTimestamp("expire_at").toInstant().toString(),
                rs.getTimestamp("pin_end_at") == null ? null : rs.getTimestamp("pin_end_at").toInstant().toString(),
                rs.getString("reject_reason")), userId);
        return ApiResponse.ok(posts);
    }

    @PostMapping("/posts/{id}/renew")
    @Transactional
    public ApiResponse<PostMutation> renew(@PathVariable long id) {
        long userId = AuthContext.requireUserId();
        List<PostRow> rows = jdbc.query("""
                SELECT user_id,status,site_id,category_id,title,content,address_text,contact_name,contact_phone,
                       COALESCE(images_json,'[]') images_json,video_url,COALESCE(content_format,'PLAIN') content_format
                FROM posts WHERE id=?
                """, (rs, rowNum) -> new PostRow(
                rs.getLong("user_id"), rs.getString("status"), rs.getLong("site_id"), rs.getLong("category_id"),
                rs.getString("title"), rs.getString("content"), rs.getString("address_text"), rs.getString("contact_name"),
                rs.getString("contact_phone"), rs.getString("images_json"), rs.getString("video_url"), rs.getString("content_format")), id);
        if (rows.isEmpty()) throw new IllegalArgumentException("信息不存在");
        PostRow post = rows.get(0);
        if (post.userId() != userId) throw new IllegalArgumentException("只能重新发布本人信息");
        if (!"EXPIRED".equals(post.status())) throw new IllegalArgumentException("只有已过期信息可以重新发布");
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO post_revisions(post_id,user_id,site_id,category_id,title,content,address_text,contact_name,contact_phone,
                                               images_json,video_url,content_format,review_status,created_at)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,'PENDING',CURRENT_TIMESTAMP)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, id); ps.setLong(2, userId); ps.setLong(3, post.siteId()); ps.setLong(4, post.categoryId());
            ps.setString(5, post.title()); ps.setString(6, post.content()); ps.setString(7, post.addressText());
            ps.setString(8, post.contactName()); ps.setString(9, post.contactPhone());
            ps.setString(10, post.imagesJson()); ps.setString(11, post.videoUrl()); ps.setString(12, post.contentFormat());
            return ps;
        }, keyHolder);
        long revisionId = com.garment.recruit.common.DbKeys.requireId(keyHolder);
        jdbc.update("UPDATE posts SET status='PENDING',pending_revision_id=?,published_at=NULL,expire_at=NULL WHERE id=? AND status='EXPIRED'", revisionId, id);
        jdbc.update("INSERT INTO audit_logs(actor_id,action,target_type,target_id,detail,created_at) VALUES (?,?,?,?,?,CURRENT_TIMESTAMP)",
                userId, "POST_RENEW", "POST", id, com.garment.recruit.common.JsonDetails.note("用户重新发布已过期信息"));
        return ApiResponse.ok(new PostMutation(String.valueOf(id), "PENDING"));
    }

    public record MyPost(long id, String title, String contentText, String status, String categoryName, String siteName,
                         String createdAt, String publishedAt, String expireAt, String pinEndAt, String rejectReason) {}
    public record PostMutation(String postId, String status) {}
    private record PostRow(long userId, String status, long siteId, long categoryId, String title, String content,
                           String addressText, String contactName, String contactPhone, String imagesJson, String videoUrl, String contentFormat) {}
}

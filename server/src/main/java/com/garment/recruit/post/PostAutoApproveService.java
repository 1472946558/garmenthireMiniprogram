package com.garment.recruit.post;

import com.garment.recruit.common.JsonDetails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class PostAutoApproveService {
    private final JdbcTemplate jdbc;
    private final boolean enabled;
    private final int dailyLimit;

    public PostAutoApproveService(JdbcTemplate jdbc,
                                  @Value("${app.auto-approve-low-risk:false}") boolean enabled,
                                  @Value("${app.auto-approve-daily-limit:3}") int dailyLimit) {
        this.jdbc = jdbc;
        this.enabled = enabled;
        this.dailyLimit = Math.max(1, dailyLimit);
    }

    @Transactional
    public boolean tryApprove(long postId, long userId, long revisionId, String title, String content,
                              String textSecurityStatus, String imagesJson, String videoUrl) {
        if (!enabled || !"PASS".equals(textSecurityStatus)) return false;
        if (imagesJson != null && !imagesJson.isBlank() && !"[]".equals(imagesJson.trim())) return false;
        if (videoUrl != null && !videoUrl.isBlank()) return false;
        if (title == null || title.trim().length() < 2 || content == null || content.trim().length() < 5) return false;

        String phone = jdbc.queryForObject("SELECT phone FROM users WHERE id=?", String.class, userId);
        String userStatus = jdbc.queryForObject("SELECT status FROM users WHERE id=?", String.class, userId);
        if (phone == null || phone.isBlank() || !"ACTIVE".equals(userStatus)) return false;

        Timestamp dayAgo = Timestamp.from(Instant.now().minus(1, ChronoUnit.DAYS));
        Timestamp weekAgo = Timestamp.from(Instant.now().minus(7, ChronoUnit.DAYS));

        Integer pendingReports = jdbc.queryForObject("""
                SELECT COUNT(*) FROM reports r JOIN posts p ON p.id=r.post_id
                WHERE p.user_id=? AND r.status='PENDING'
                """, Integer.class, userId);
        if (pendingReports != null && pendingReports > 0) return false;

        Integer recentRejected = jdbc.queryForObject("""
                SELECT COUNT(*) FROM posts WHERE user_id=? AND status='REJECTED' AND created_at>?
                """, Integer.class, userId, weekAgo);
        if (recentRejected != null && recentRejected > 0) return false;

        Integer dailyCount = jdbc.queryForObject("""
                SELECT COUNT(*) FROM posts WHERE user_id=? AND status='PUBLISHED' AND published_at>?
                """, Integer.class, userId, dayAgo);
        if (dailyCount != null && dailyCount >= dailyLimit) return false;

        Integer duplicate = jdbc.queryForObject("""
                SELECT COUNT(*) FROM posts WHERE user_id=? AND title=? AND content=? AND created_at>? AND id<>?
                """, Integer.class, userId, title.trim(), content.trim(), dayAgo, postId);
        if (duplicate != null && duplicate > 0) return false;

        String categoryCode = jdbc.queryForObject("SELECT c.code FROM posts p JOIN categories c ON c.id=p.category_id WHERE p.id=?", String.class, postId);
        Timestamp expireAt = PostValidityPolicy.expireAt(categoryCode);
        int updated = jdbc.update("""
                UPDATE posts SET status='PUBLISHED',published_at=CURRENT_TIMESTAMP,refresh_at=CURRENT_TIMESTAMP,
                       expire_at=?,published_revision_id=?,pending_revision_id=NULL
                WHERE id=? AND status='PENDING'
                """, expireAt, revisionId, postId);
        if (updated == 0) return false;
        jdbc.update("UPDATE post_revisions SET review_status='APPROVED',review_reason=? WHERE id=?",
                "低风险自动审核通过", revisionId);
        jdbc.update("INSERT INTO audit_logs(actor_id,action,target_type,target_id,detail,created_at) VALUES (1,'AUTO_APPROVE_LOW_RISK','POST',?,?,CURRENT_TIMESTAMP)",
                postId, JsonDetails.of("rule", "phone_verified_text_pass_no_media"));
        return true;
    }
}

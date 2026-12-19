package com.garment.recruit.post;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;

/**
 * 统一“审核通过并发布”的状态变更，避免发布、商家审核、自动审核和申诉恢复
 * 各自维护一套 published_at / refresh_at / expire_at / revision 指针 SQL。
 */
@Service
public class PostPublicationService {
    private static final String PUBLISH_PENDING_SQL = """
            UPDATE posts SET status='PUBLISHED',published_at=CURRENT_TIMESTAMP,refresh_at=CURRENT_TIMESTAMP,
                   expire_at=?,published_revision_id=?,pending_revision_id=NULL
            WHERE id=? AND status='PENDING'
            """;
    private static final String PUBLISH_CURRENT_SQL = """
            UPDATE posts SET status='PUBLISHED',published_at=CURRENT_TIMESTAMP,refresh_at=CURRENT_TIMESTAMP,
                   expire_at=?,published_revision_id=?,pending_revision_id=NULL
            WHERE id=?
            """;
    private static final String PUBLISH_FROM_APPEAL_SQL = """
            UPDATE posts SET status='PUBLISHED',published_at=CURRENT_TIMESTAMP,refresh_at=CURRENT_TIMESTAMP,
                   expire_at=?,published_revision_id=COALESCE(?,published_revision_id),pending_revision_id=NULL
            WHERE id=?
            """;

    private final JdbcTemplate jdbc;

    public PostPublicationService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * 仅允许待审核信息转为已发布；返回 0 表示状态已变化。
     */
    public int publishPending(long postId, long revisionId) {
        return jdbc.update(PUBLISH_PENDING_SQL, expireAtForPost(postId), revisionId, postId);
    }

    /**
     * 管理员后台直接审核通过当前待审核版本。
     */
    public int publishCurrent(long postId, long revisionId) {
        return jdbc.update(PUBLISH_CURRENT_SQL, expireAtForPost(postId), revisionId, postId);
    }

    /**
     * 申诉通过后恢复发布。旧版本可能没有可用的 revision，保留原有 published_revision_id。
     */
    public int publishFromAppeal(long postId, Long revisionId) {
        return jdbc.update(PUBLISH_FROM_APPEAL_SQL, expireAtForPost(postId), revisionId, postId);
    }

    private Timestamp expireAtForPost(long postId) {
        String categoryCode = jdbc.queryForObject(
                "SELECT c.code FROM posts p JOIN categories c ON c.id=p.category_id WHERE p.id=?",
                String.class, postId);
        return PostValidityPolicy.expireAt(categoryCode);
    }
}

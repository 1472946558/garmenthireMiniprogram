package com.garment.recruit.post;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PostExpiryScheduler {
    private static final Logger log = LoggerFactory.getLogger(PostExpiryScheduler.class);
    private final JdbcTemplate jdbc;

    public PostExpiryScheduler(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Scheduled(fixedDelayString = "${app.post-expiry-ms:3600000}")
    public void expireDuePosts() {
        int expired = jdbc.update("UPDATE posts SET status='EXPIRED' WHERE status='PUBLISHED' AND expire_at IS NOT NULL AND expire_at<=CURRENT_TIMESTAMP AND category_id NOT IN (SELECT id FROM categories WHERE code='RECRUIT')");
        if (expired > 0) log.info("已过期下架信息数量: {}", expired);
    }
}

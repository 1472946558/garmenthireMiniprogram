package com.garment.recruit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("dev")
class Fix01FoundationTest {
    @Autowired JdbcTemplate jdbc;

    @Test
    void flywayAppliedAllDevMigrations() {
        Integer versions = jdbc.queryForObject("SELECT COUNT(*) FROM \"flyway_schema_history\"", Integer.class);
        assertTrue(versions >= 4, "expected the four FIX-01-compatible migrations to be applied");
    }

    @Test
    void allSixGroupsAndTwentyNineChildStationsExist() {
        assertEquals(6, jdbc.queryForObject("SELECT COUNT(*) FROM sites WHERE level=1", Integer.class));
        assertEquals(29, jdbc.queryForObject("SELECT COUNT(*) FROM sites WHERE level=2", Integer.class));
        assertEquals("狮岭镇", jdbc.queryForObject("SELECT name FROM sites WHERE id=38", String.class));
    }

    @Test
    void sixCategoriesKeepStableOrderAndNames() {
        var names = jdbc.query("SELECT name FROM categories ORDER BY sort_order", (rs, n) -> rs.getString(1));
        assertEquals(java.util.List.of("招工", "出租/转让", "裁片外发", "寻找货源", "简历库", "商业推广"), names);
    }

    @Test
    void developmentDataIsVisibleOnlyInDevProfile() {
        assertTrue(jdbc.queryForObject("SELECT COUNT(*) FROM posts", Integer.class) >= 50);
        assertEquals("dev-user", jdbc.queryForObject("SELECT openid FROM users WHERE id=1", String.class));
    }

    @Test
    void auditLogJsonCanBeWrittenAndRead() {
        jdbc.update("INSERT INTO audit_logs(actor_id,action,target_type,target_id,detail,created_at) VALUES (1,'FIX01_JSON','TEST',1,'{\"ok\":true}',CURRENT_TIMESTAMP)");
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs WHERE action='FIX01_JSON'", Integer.class));
    }

    @Test
    void postIdsUseDatabaseIdentityInsteadOfMaxPlusOne() {
        String identity = jdbc.queryForObject("SELECT IS_IDENTITY FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME='POSTS' AND COLUMN_NAME='ID'", String.class);
        assertEquals("YES", identity);
    }

    @Test
    void concurrentPostsReceiveDistinctDatabaseGeneratedIds() throws Exception {
        var executor = Executors.newFixedThreadPool(4);
        try {
            var jobs = java.util.stream.IntStream.range(0, 8).<Callable<Long>>mapToObj(i -> () -> {
                var keyHolder = new org.springframework.jdbc.support.GeneratedKeyHolder();
                jdbc.update(connection -> {
                    PreparedStatement ps = connection.prepareStatement("INSERT INTO posts(user_id,category_id,site_id,title,content,extra_data,contact_name,contact_phone,address_text,status,is_pinned,published_at,created_at,refresh_at) VALUES (1,1,2,?,?, '{}', 'FIX01', NULL, NULL, 'PENDING', FALSE, NULL, CURRENT_TIMESTAMP, NULL)", Statement.RETURN_GENERATED_KEYS);
                    ps.setString(1, "FIX01-CONCURRENT-" + i); ps.setString(2, "concurrency"); return ps;
                }, keyHolder);
                return keyHolder.getKey().longValue();
            }).toList();
            Set<Long> ids = new HashSet<>();
            for (var future : executor.invokeAll(jobs)) ids.add(future.get());
            assertEquals(8, ids.size());
        } finally {
            executor.shutdownNow();
            jdbc.update("DELETE FROM posts WHERE title LIKE 'FIX01-CONCURRENT-%'");
        }
    }
}

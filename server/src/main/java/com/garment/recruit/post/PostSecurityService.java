package com.garment.recruit.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Service
public class PostSecurityService {
    private static final Logger log = LoggerFactory.getLogger(PostSecurityService.class);

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final WechatContentSecurityClient client;
    private final String publicBaseUrl;

    public PostSecurityService(JdbcTemplate jdbc, ObjectMapper objectMapper, WechatContentSecurityClient client,
                               @Value("${app.public-base-url:https://api.yyfzq.cn}") String publicBaseUrl) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.client = client;
        this.publicBaseUrl = publicBaseUrl == null ? "" : publicBaseUrl.replaceAll("/$", "");
    }

    public WechatContentSecurityClient.TextCheck checkText(String title, String content, String openid) {
        return client.checkText((title == null ? "" : title) + "\n" + (content == null ? "" : content), openid);
    }

    @Transactional
    public void recordChecks(long postId, String imagesJson, String openid, WechatContentSecurityClient.TextCheck text) {
        insertCheck(postId, "TEXT", null, null, text.status(), text.suggest(), text.label(), text.detail());
        if (client.isEnabled()) {
            try {
                JsonNode images = objectMapper.readTree(imagesJson == null || imagesJson.isBlank() ? "[]" : imagesJson);
                if (images.isArray()) {
                    for (JsonNode image : images) {
                        if (!image.isTextual() || image.asText().isBlank()) continue;
                        String url = absoluteUrl(image.asText().trim());
                        WechatContentSecurityClient.MediaCheck media = client.checkMedia(url, openid);
                        insertCheck(postId, "IMAGE", url, media.traceId(), media.status(), null, null, media.detail());
                    }
                }
            } catch (Exception e) {
                log.warn("Unable to submit media checks for post {}: {}", postId, e.getMessage());
                insertCheck(postId, "IMAGE", null, null, "ERROR", null, null, "media check submission failed");
            }
        }
        aggregate(postId);
    }

    @Transactional
    public void handleCallback(String traceId, String suggest, String label, String detail) {
        if (traceId == null || traceId.isBlank()) return;
        List<Long> postIds = jdbc.query("SELECT post_id FROM post_security_checks WHERE trace_id=?",
                (rs, rowNum) -> rs.getLong(1), traceId);
        if (postIds.isEmpty()) {
            log.warn("Unknown media security trace_id: {}", traceId);
            return;
        }
        String status = mapSuggest(suggest);
        jdbc.update("UPDATE post_security_checks SET status=?,suggest=?,label=?,detail_json=?,updated_at=CURRENT_TIMESTAMP WHERE trace_id=?",
                status, suggest, label, jsonDetail(detail), traceId);
        for (Long postId : postIds) aggregate(postId);
    }

    private void aggregate(long postId) {
        List<String> statuses = jdbc.query("SELECT status FROM post_security_checks WHERE post_id=?",
                (rs, rowNum) -> rs.getString(1), postId);
        String next = "UNKNOWN";
        if (statuses.contains("RISKY")) next = "RISKY";
        else if (statuses.contains("ERROR")) next = "ERROR";
        else if (statuses.contains("PENDING")) next = "PENDING";
        else if (statuses.contains("REVIEW")) next = "REVIEW";
        else if (!statuses.isEmpty() && statuses.stream().allMatch("PASS"::equals)) next = "PASS";
        else if (statuses.contains("MANUAL") || statuses.contains("DISABLED")) next = "MANUAL";
        jdbc.update("UPDATE posts SET security_status=? WHERE id=?", next, postId);
        if ("RISKY".equals(next)) {
            jdbc.update("UPDATE posts SET status='REJECTED' WHERE id=? AND status='PENDING'", postId);
            jdbc.update("UPDATE posts SET status='OFFLINE' WHERE id=? AND status='PUBLISHED'", postId);
            jdbc.update("INSERT INTO audit_logs(actor_id,action,target_type,target_id,detail,created_at) VALUES (1,'CONTENT_SECURITY_RISKY','POST',?,?,CURRENT_TIMESTAMP)",
                    postId, "{\"source\":\"WECHAT_MEDIA_CHECK\"}");
        }
    }

    private void insertCheck(long postId, String type, String mediaUrl, String traceId, String status,
                             String suggest, String label, String detail) {
        jdbc.update("""
                INSERT INTO post_security_checks(post_id,check_type,media_url,trace_id,status,suggest,label,detail_json,created_at,updated_at)
                VALUES (?,?,?,?,?,?,?,?,?,?)
                """, postId, type, mediaUrl, traceId, status, suggest, label, jsonDetail(detail),
                Timestamp.from(Instant.now()), Timestamp.from(Instant.now()));
    }

    private String absoluteUrl(String value) {
        if (value.startsWith("http://") || value.startsWith("https://")) return value;
        return publicBaseUrl + (value.startsWith("/") ? value : "/" + value);
    }

    private static String mapSuggest(String suggest) {
        if ("pass".equalsIgnoreCase(suggest)) return "PASS";
        if ("risky".equalsIgnoreCase(suggest)) return "RISKY";
        return "REVIEW";
    }

    private String jsonDetail(String value) {
        if (value == null || value.isBlank()) return null;
        String limited = value.length() > 3900 ? value.substring(0, 3900) : value;
        try {
            objectMapper.readTree(limited);
            return limited;
        } catch (Exception ignored) {
            try {
                return objectMapper.writeValueAsString(limited);
            } catch (Exception e) {
                return null;
            }
        }
    }
}

package com.garment.recruit.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

@Service
public class PostFeedService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public PostFeedService(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public PostPage search(Long siteId, Long subSiteId, Long categoryId, String categoryCode, Long filterOptionId, String keyword, Long userId, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, pageSize));
        StringBuilder where = new StringBuilder(" WHERE p.status='PUBLISHED' AND p.published_at IS NOT NULL AND (p.expire_at IS NULL OR p.expire_at > CURRENT_TIMESTAMP) AND s.enabled=TRUE AND c.enabled=TRUE ");
        List<Object> args = new ArrayList<>();
        if (subSiteId != null) {
            where.append(" AND p.site_id=? "); args.add(subSiteId);
            if (siteId != null) { where.append(" AND EXISTS (SELECT 1 FROM sites selected_sub WHERE selected_sub.id=p.site_id AND selected_sub.parent_id=? AND selected_sub.enabled=TRUE) "); args.add(siteId); }
        } else if (siteId != null) {
            where.append(" AND (p.site_id=? OR EXISTS (SELECT 1 FROM sites child WHERE child.id=p.site_id AND child.parent_id=? AND child.enabled=TRUE)) "); args.add(siteId); args.add(siteId);
        }
        if (categoryId != null) { where.append(" AND p.category_id=? "); args.add(categoryId); }
        if (categoryCode != null && !categoryCode.isBlank()) { where.append(" AND c.code=? "); args.add(categoryCode.trim()); }
        if (filterOptionId != null) {
            where.append(" AND EXISTS (SELECT 1 FROM post_filter_relations pfr JOIN category_filter_options fo ON fo.id=pfr.option_id JOIN category_filter_groups fg ON fg.id=fo.group_id WHERE pfr.post_id=p.id AND fo.id=? AND fg.category_id=p.category_id AND fo.enabled=TRUE AND fg.enabled=TRUE) ");
            args.add(filterOptionId);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (p.title LIKE ? OR p.content LIKE ? OR COALESCE(p.address_text,'') LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            args.add(like); args.add(like); args.add(like);
        }
        String from = " FROM posts p JOIN categories c ON c.id=p.category_id JOIN sites s ON s.id=p.site_id JOIN users u ON u.id=p.user_id " + where;
        long total = jdbc.queryForObject("SELECT COUNT(*)" + from, Long.class, args.toArray());
        int offset = (safePage - 1) * safeSize;
        List<Object> listArgs = new ArrayList<>(args);
        listArgs.add(safeSize); listArgs.add(offset);
        String activePin = "EXISTS (SELECT 1 FROM pin_entitlements pe WHERE pe.post_id=p.id AND pe.status='ACTIVE' AND pe.cancelled_at IS NULL AND pe.start_at<=CURRENT_TIMESTAMP AND pe.end_at>CURRENT_TIMESTAMP)";
        String activeRefresh = "(SELECT MAX(pe.refresh_at) FROM pin_entitlements pe WHERE pe.post_id=p.id AND pe.status='ACTIVE' AND pe.cancelled_at IS NULL AND pe.start_at<=CURRENT_TIMESTAMP AND pe.end_at>CURRENT_TIMESTAMP)";
        String sql = "SELECT p.id,p.user_id,p.category_id,c.code category_code,c.name category_name,p.site_id,s.name site_name,p.title,p.content,p.content_format,p.address_text,p.contact_name,p.contact_phone,p.extra_data,p.images_json,p.video_url,p.expire_at,p.published_at,p.created_at,p.refresh_at,u.cert_badges," +
                "CASE WHEN " + activePin + " THEN TRUE ELSE FALSE END is_pinned," +
                "CASE WHEN EXISTS (SELECT 1 FROM pin_entitlements pe WHERE pe.post_id=p.id AND pe.pin_type='PAID' AND pe.status='ACTIVE' AND pe.cancelled_at IS NULL AND pe.start_at<=CURRENT_TIMESTAMP AND pe.end_at>CURRENT_TIMESTAMP) THEN 'PAID' WHEN EXISTS (SELECT 1 FROM pin_entitlements pe WHERE pe.post_id=p.id AND pe.pin_type='FREE' AND pe.status='ACTIVE' AND pe.cancelled_at IS NULL AND pe.start_at<=CURRENT_TIMESTAMP AND pe.end_at>CURRENT_TIMESTAMP) THEN 'FREE' ELSE 'NONE' END pin_type," +
                "p.status," +
                "COALESCE(" + activeRefresh + ",p.refresh_at,p.published_at) ranking_at," +
                "CASE WHEN ? IS NOT NULL AND EXISTS (SELECT 1 FROM favorites f WHERE f.post_id=p.id AND f.user_id=?) THEN TRUE ELSE FALSE END is_favorited" + from +
                " ORDER BY CASE WHEN " + activePin + " THEN 1 ELSE 0 END DESC, ranking_at DESC, p.published_at DESC, p.id DESC LIMIT ? OFFSET ?";
        List<Object> selectArgs = new ArrayList<>();
        selectArgs.add(userId); selectArgs.add(userId);
        selectArgs.addAll(listArgs);
        List<PostSummary> list = jdbc.query(sql, (rs, n) -> {
            String content = rs.getString("content");
            String contentFormat = rs.getString("content_format");
            return new PostSummary(
                    String.valueOf(rs.getLong("id")), String.valueOf(rs.getLong("user_id")), String.valueOf(rs.getLong("category_id")),
                    rs.getString("category_code"), rs.getString("category_name"), String.valueOf(rs.getLong("site_id")), rs.getString("site_name"),
                    rs.getString("title"), content, plainContent(content, contentFormat), contentFormat, rs.getString("cert_badges"),
                    rs.getString("address_text"), rs.getString("contact_name"), visiblePhone(rs.getString("contact_phone"), userId),
                    rs.getString("extra_data"), images(rs.getString("images_json")), rs.getString("video_url"),
                    rs.getBoolean("is_pinned"), rs.getString("pin_type"), rs.getString("status"),
                    iso(rs.getTimestamp("ranking_at")), iso(rs.getTimestamp("published_at")), iso(rs.getTimestamp("expire_at")),
                    iso(rs.getTimestamp("created_at")), rs.getBoolean("is_favorited"));
        }, selectArgs.toArray());
        return new PostPage(list, total, safePage, safeSize, offset + list.size() < total);
    }

    public PostSummary findVisibleById(Long postId, Long userId) {
        String activePin = "EXISTS (SELECT 1 FROM pin_entitlements pe WHERE pe.post_id=p.id AND pe.status='ACTIVE' AND pe.cancelled_at IS NULL AND pe.start_at<=CURRENT_TIMESTAMP AND pe.end_at>CURRENT_TIMESTAMP)";
        String activeRefresh = "(SELECT MAX(pe.refresh_at) FROM pin_entitlements pe WHERE pe.post_id=p.id AND pe.status='ACTIVE' AND pe.cancelled_at IS NULL AND pe.start_at<=CURRENT_TIMESTAMP AND pe.end_at>CURRENT_TIMESTAMP)";
        String sql = "SELECT p.id,p.user_id,p.category_id,c.code category_code,c.name category_name,p.site_id,s.name site_name,p.title,p.content,p.content_format,p.address_text,p.contact_name,p.contact_phone,p.extra_data,p.images_json,p.video_url,p.expire_at,p.published_at,p.created_at,p.refresh_at,u.cert_badges," +
                "CASE WHEN " + activePin + " THEN TRUE ELSE FALSE END is_pinned," +
                "CASE WHEN EXISTS (SELECT 1 FROM pin_entitlements pe WHERE pe.post_id=p.id AND pe.pin_type='PAID' AND pe.status='ACTIVE' AND pe.cancelled_at IS NULL AND pe.start_at<=CURRENT_TIMESTAMP AND pe.end_at>CURRENT_TIMESTAMP) THEN 'PAID' WHEN EXISTS (SELECT 1 FROM pin_entitlements pe WHERE pe.post_id=p.id AND pe.pin_type='FREE' AND pe.status='ACTIVE' AND pe.cancelled_at IS NULL AND pe.start_at<=CURRENT_TIMESTAMP AND pe.end_at>CURRENT_TIMESTAMP) THEN 'FREE' ELSE 'NONE' END pin_type," +
                "p.status," +
                "COALESCE(" + activeRefresh + ",p.refresh_at,p.published_at) ranking_at," +
                "CASE WHEN ? IS NOT NULL AND EXISTS (SELECT 1 FROM favorites f WHERE f.post_id=p.id AND f.user_id=?) THEN TRUE ELSE FALSE END is_favorited" +
                " FROM posts p JOIN categories c ON c.id=p.category_id JOIN sites s ON s.id=p.site_id JOIN users u ON u.id=p.user_id" +
                " WHERE p.id=? AND s.enabled=TRUE AND c.enabled=TRUE AND ((p.status='PUBLISHED' AND p.published_at IS NOT NULL AND (p.expire_at IS NULL OR p.expire_at > CURRENT_TIMESTAMP)) OR (p.user_id=? AND p.status<>'DELETED'))";
        return jdbc.query(sql, (rs, n) -> {
            String content = rs.getString("content");
            String contentFormat = rs.getString("content_format");
            return new PostSummary(
                    String.valueOf(rs.getLong("id")), String.valueOf(rs.getLong("user_id")), String.valueOf(rs.getLong("category_id")),
                    rs.getString("category_code"), rs.getString("category_name"), String.valueOf(rs.getLong("site_id")), rs.getString("site_name"),
                    rs.getString("title"), content, plainContent(content, contentFormat), contentFormat, rs.getString("cert_badges"),
                    rs.getString("address_text"), rs.getString("contact_name"), visiblePhone(rs.getString("contact_phone"), userId),
                    rs.getString("extra_data"), images(rs.getString("images_json")), rs.getString("video_url"),
                    rs.getBoolean("is_pinned"), rs.getString("pin_type"), rs.getString("status"),
                    iso(rs.getTimestamp("ranking_at")), iso(rs.getTimestamp("published_at")), iso(rs.getTimestamp("expire_at")),
                    iso(rs.getTimestamp("created_at")), rs.getBoolean("is_favorited"));
        }, userId, userId, postId, userId).stream().findFirst().orElse(null);
    }

    private static String visiblePhone(String phone, Long viewerUserId) {
        if (phone == null || phone.isBlank() || viewerUserId != null) return phone;
        String digits = phone.replaceAll("\\D", "");
        if (digits.length() >= 7) return digits.substring(0, 3) + "****" + digits.substring(digits.length() - 4);
        return "登录后查看";
    }

    private static String iso(Timestamp timestamp) { return timestamp == null ? null : timestamp.toInstant().toString(); }

    public record PostPage(List<PostSummary> list, long total, int page, int pageSize, boolean hasMore) {}
    private List<String> images(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        try {
            JsonNode node = objectMapper.readTree(raw);
            if (!node.isArray()) return List.of();
            List<String> values = new ArrayList<>();
            for (JsonNode item : node) if (item.isTextual() && !item.asText().isBlank()) values.add(item.asText());
            return values;
        } catch (Exception e) {
            return List.of();
        }
    }

    public static String plainContent(String content, String format) {
        return "RICH".equalsIgnoreCase(format) ? RichTextSanitizer.plain(content) : content;
    }

    public record PostSummary(String id, String userId, String categoryId, String categoryCode, String categoryName,
                              String siteId, String siteName, String title, String content, String contentText, String contentFormat, String certBadges,
                              String addressText, String contactName, String contactPhone, String extraData, List<String> images, String videoUrl,
                              boolean isPinned, String pinType, String status, String refreshAt, String publishedAt, String expireAt, String createdAt, boolean isFavorited) {}
}

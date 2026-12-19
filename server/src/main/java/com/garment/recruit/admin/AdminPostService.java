package com.garment.recruit.admin;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.garment.recruit.common.DbKeys;
import com.garment.recruit.common.JsonDetails;
import com.garment.recruit.post.PostValidityPolicy;
import com.garment.recruit.post.RichTextSanitizer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.List;

@Service
public class AdminPostService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final AdminAuditService audit;
    private final CategoryFieldService categoryFieldService;

    public AdminPostService(JdbcTemplate jdbc, ObjectMapper objectMapper, AdminAuditService audit,
                            CategoryFieldService categoryFieldService) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.audit = audit;
        this.categoryFieldService = categoryFieldService;
    }

    @Transactional
    public long create(AdminPostRequest request, long adminId) {
        Normalized normalized = normalize(request);
        long platformUserId = platformUserId();
        Timestamp expireAt = PostValidityPolicy.expireAt(normalized.categoryCode());
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO posts(user_id,category_id,site_id,title,content,extra_data,contact_name,contact_phone,address_text,
                                      status,is_pinned,published_at,created_at,refresh_at,images_json,video_url,content_format,expire_at,security_status)
                    VALUES (?,?,?,?,?,?,?,?,?,'PUBLISHED',FALSE,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,?,?,?,?,'ADMIN')
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, platformUserId); ps.setLong(2, normalized.categoryId()); ps.setLong(3, normalized.siteId());
            ps.setString(4, normalized.title()); ps.setString(5, normalized.content()); ps.setString(6, normalized.extraData());
            ps.setString(7, normalized.contactName()); ps.setString(8, normalized.contactPhone()); ps.setString(9, normalized.addressText());
            ps.setString(10, normalized.imagesJson()); ps.setString(11, normalized.videoUrl()); ps.setString(12, normalized.contentFormat());
            ps.setTimestamp(13, expireAt);
            return ps;
        }, keyHolder);
        long postId = DbKeys.requireId(keyHolder);
        long revisionId = insertRevision(postId, platformUserId, normalized, "管理员发布");
        jdbc.update("UPDATE posts SET published_revision_id=? WHERE id=?", revisionId, postId);
        audit.log(adminId, "ADMIN_POST_CREATE", "POST", postId, java.util.Map.of("category", normalized.categoryCode()));
        return postId;
    }

    @Transactional
    public void update(long postId, AdminPostRequest request, long adminId) {
        Normalized normalized = normalize(request);
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM posts WHERE id=? AND status<>'DELETED'", Integer.class, postId);
        if (exists == null || exists == 0) throw new IllegalArgumentException("信息不存在或已删除");
        long platformUserId = platformUserId();
        long revisionId = insertRevision(postId, platformUserId, normalized, "管理员编辑");
        Timestamp expireAt = PostValidityPolicy.expireAt(normalized.categoryCode());
        jdbc.update("""
                UPDATE posts SET category_id=?,site_id=?,title=?,content=?,extra_data=?,contact_name=?,contact_phone=?,address_text=?,
                       images_json=?,video_url=?,content_format=?,status='PUBLISHED',security_status='ADMIN',
                       published_at=CURRENT_TIMESTAMP,refresh_at=CURRENT_TIMESTAMP,expire_at=?,pending_revision_id=NULL,published_revision_id=?
                WHERE id=?
                """, normalized.categoryId(), normalized.siteId(), normalized.title(), normalized.content(), normalized.extraData(),
                normalized.contactName(), normalized.contactPhone(), normalized.addressText(), normalized.imagesJson(), normalized.videoUrl(),
                normalized.contentFormat(), expireAt, revisionId, postId);
        audit.log(adminId, "ADMIN_POST_UPDATE", "POST", postId, java.util.Map.of("category", normalized.categoryCode()));
    }

    @Transactional
    public void delete(long postId, long adminId) {
        int changed = jdbc.update("UPDATE posts SET status='DELETED',pending_revision_id=NULL WHERE id=? AND status<>'DELETED'", postId);
        if (changed == 0) throw new IllegalArgumentException("信息不存在或已删除");
        jdbc.update("UPDATE pin_entitlements SET status='CANCELLED',cancelled_at=CURRENT_TIMESTAMP,cancel_reason='管理员删除' WHERE post_id=? AND status='ACTIVE'", postId);
        audit.log(adminId, "ADMIN_POST_DELETE", "POST", postId, java.util.Map.of("note", "管理员删除"));
    }

    public List<AdminPostView> list() {
        return jdbc.query("""
                SELECT p.id,p.category_id,p.site_id,p.title,p.content,p.content_format,p.address_text,p.contact_name,p.contact_phone,
                       p.images_json,p.video_url,p.extra_data,p.status,p.security_status,p.created_at,p.published_at,
                       EXISTS (SELECT 1 FROM pin_entitlements pe WHERE pe.post_id=p.id AND pe.status='ACTIVE' AND pe.cancelled_at IS NULL AND pe.start_at<=CURRENT_TIMESTAMP AND pe.end_at>CURRENT_TIMESTAMP) is_pinned,
                       p.user_id,c.name category_name,s.name site_name,COALESCE(u.nickname,'平台') nickname
                FROM posts p JOIN categories c ON c.id=p.category_id JOIN sites s ON s.id=p.site_id
                LEFT JOIN users u ON u.id=p.user_id
                WHERE p.status<>'DELETED' ORDER BY p.id DESC LIMIT 100
                """, (rs, rowNum) -> map(rs));
    }

    public AdminPostView detail(long postId) {
        List<AdminPostView> rows = jdbc.query("""
                SELECT p.id,p.category_id,p.site_id,p.title,p.content,p.content_format,p.address_text,p.contact_name,p.contact_phone,
                       p.images_json,p.video_url,p.extra_data,p.status,p.security_status,p.created_at,p.published_at,
                       EXISTS (SELECT 1 FROM pin_entitlements pe WHERE pe.post_id=p.id AND pe.status='ACTIVE' AND pe.cancelled_at IS NULL AND pe.start_at<=CURRENT_TIMESTAMP AND pe.end_at>CURRENT_TIMESTAMP) is_pinned,
                       p.user_id,c.name category_name,s.name site_name,COALESCE(u.nickname,'平台') nickname
                FROM posts p JOIN categories c ON c.id=p.category_id JOIN sites s ON s.id=p.site_id
                LEFT JOIN users u ON u.id=p.user_id WHERE p.id=? AND p.status<>'DELETED'
                """, (rs, rowNum) -> map(rs), postId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private long insertRevision(long postId, long userId, Normalized n, String reason) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO post_revisions(post_id,user_id,site_id,category_id,title,content,address_text,contact_name,contact_phone,
                                               images_json,video_url,content_format,review_status,review_reason,created_at)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,'APPROVED',?,CURRENT_TIMESTAMP)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, postId); ps.setLong(2, userId); ps.setLong(3, n.siteId()); ps.setLong(4, n.categoryId());
            ps.setString(5, n.title()); ps.setString(6, n.content()); ps.setString(7, n.addressText());
            ps.setString(8, n.contactName()); ps.setString(9, n.contactPhone()); ps.setString(10, n.imagesJson());
            ps.setString(11, n.videoUrl()); ps.setString(12, n.contentFormat()); ps.setString(13, reason);
            return ps;
        }, keyHolder);
        return DbKeys.requireId(keyHolder);
    }

    private long platformUserId() {
        List<Long> ids = jdbc.query("SELECT id FROM users WHERE openid='__platform_admin__'", (rs, n) -> rs.getLong(1));
        if (!ids.isEmpty()) return ids.get(0);
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("INSERT INTO users(openid,nickname,status,created_at) VALUES ('__platform_admin__','平台','ACTIVE',CURRENT_TIMESTAMP)", Statement.RETURN_GENERATED_KEYS);
            return ps;
        }, keyHolder);
        return DbKeys.requireId(keyHolder);
    }

    private Normalized normalize(AdminPostRequest request) {
        if (request == null) throw new IllegalArgumentException("信息不能为空");
        if (request.categoryId() <= 0 || request.siteId() <= 0) throw new IllegalArgumentException("请选择分类和站点");
        String title = request.title() == null ? "" : request.title().trim();
        String format = request.contentFormat() == null || request.contentFormat().isBlank() ? "PLAIN" : request.contentFormat().trim().toUpperCase();
        if (!format.equals("PLAIN") && !format.equals("RICH")) throw new IllegalArgumentException("内容格式不合法");
        String content = format.equals("RICH") ? RichTextSanitizer.sanitize(request.content()) : request.content();
        if (content == null || content.isBlank()) throw new IllegalArgumentException("正文不能为空");
        if (title.isBlank()) {
            String plain = content.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
            title = plain.isBlank() ? "信息" : (plain.length() > 30 ? plain.substring(0, 30) : plain);
        }
        String phone = request.contactPhone() == null ? "" : request.contactPhone().trim();
        String categoryCode = jdbc.queryForObject("SELECT code FROM categories WHERE id=? AND enabled=TRUE", String.class, request.categoryId());
        if (categoryCode == null) throw new IllegalArgumentException("分类不存在或已停用");
        Integer siteExists = jdbc.queryForObject("SELECT COUNT(*) FROM sites WHERE id=? AND enabled=TRUE", Integer.class, request.siteId());
        if (siteExists == null || siteExists == 0) throw new IllegalArgumentException("站点不存在或已停用");
        String contactName = request.contactName() == null ? "" : request.contactName().trim();
        if ("PROMOTION".equals(categoryCode) && contactName.isBlank()) throw new IllegalArgumentException("请填写联系人");
        boolean resume = "RESUME".equals(categoryCode);
        String address = request.addressText() == null ? "" : request.addressText().trim();
        if (resume) address = "";
        String extraData = request.extraData() == null || request.extraData().isBlank() ? "{}" : request.extraData();
        try { objectMapper.readTree(extraData); } catch (Exception e) { throw new IllegalArgumentException("扩展数据必须是 JSON"); }
        categoryFieldService.validateValues(request.categoryId(), extraData);
        return new Normalized(request.categoryId(), request.siteId(), categoryCode, title, content, format,
                contactName, phone, address, resume ? "[]" : normalizeImages(request.imagesJson()), resume ? null : emptyToNull(request.videoUrl()), extraData);
    }

    private String normalizeImages(String raw) {
        if (raw == null || raw.isBlank()) return "[]";
        try {
            JsonNode node = objectMapper.readTree(raw);
            if (!node.isArray() || node.size() > 6) throw new IllegalArgumentException("图片最多 6 张");
            for (JsonNode item : node) {
                if (!item.isTextual() || item.asText().isBlank()) throw new IllegalArgumentException("图片地址不合法");
            }
            return objectMapper.writeValueAsString(node);
        } catch (IllegalArgumentException e) { throw e; }
        catch (Exception e) { throw new IllegalArgumentException("图片列表格式不正确"); }
    }

    private static String emptyToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    private AdminPostView map(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new AdminPostView(rs.getLong("id"), rs.getLong("category_id"), rs.getLong("site_id"), rs.getBoolean("is_pinned"), rs.getString("title"), rs.getString("content"), rs.getString("content_format"),
                rs.getString("address_text"), rs.getString("contact_name"), rs.getString("contact_phone"), rs.getString("images_json"),
                rs.getString("video_url"), rs.getString("extra_data"), rs.getString("status"), rs.getString("security_status"),
                rs.getString("category_name"), rs.getString("site_name"), rs.getString("nickname"),
                rs.getTimestamp("created_at") == null ? null : rs.getTimestamp("created_at").toInstant().toString(),
                rs.getTimestamp("published_at") == null ? null : rs.getTimestamp("published_at").toInstant().toString());
    }

    public record AdminPostRequest(long siteId, long categoryId, String title, String content, String contentFormat,
                                   String addressText, String contactName, String contactPhone, String imagesJson,
                                   String videoUrl, String extraData) {}
    public record AdminPostView(long id, long categoryId, long siteId, @JsonProperty("isPinned") boolean isPinned, String title, String content, String contentFormat, String addressText,
                                String contactName, String contactPhone, String imagesJson, String videoUrl, String extraData,
                                String status, String securityStatus, String categoryName, String siteName, String nickname,
                                String createdAt, String publishedAt) {}
    private record Normalized(long categoryId, long siteId, String categoryCode, String title, String content, String contentFormat,
                              String contactName, String contactPhone, String addressText, String imagesJson, String videoUrl, String extraData) {}
}

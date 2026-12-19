package com.garment.recruit.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.garment.recruit.admin.CategoryFieldService;
import com.garment.recruit.auth.AuthContext;
import com.garment.recruit.common.ApiResponse;
import com.garment.recruit.common.DbKeys;
import com.garment.recruit.common.JsonDetails;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class PostMutationController {
    private final JdbcTemplate jdbc;
    private final ContentSafetyService contentSafetyService;
    private final PostSecurityService postSecurityService;
    private final PostAutoApproveService autoApproveService;
    private final CategoryFieldService categoryFieldService;
    private final ObjectMapper objectMapper;

    public PostMutationController(JdbcTemplate jdbc, ContentSafetyService contentSafetyService,
                                  PostSecurityService postSecurityService,
                                  PostAutoApproveService autoApproveService,
                                  CategoryFieldService categoryFieldService,
                                  ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.contentSafetyService = contentSafetyService;
        this.postSecurityService = postSecurityService;
        this.autoApproveService = autoApproveService;
        this.categoryFieldService = categoryFieldService;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/posts")
    @Transactional
    public ApiResponse<PostMutation> create(@RequestBody CreatePost request) {
        // 发布人只从登录 token 取，忽略客户端传入的 userId，避免身份冒用。
        long userId = AuthContext.requireUserId();
        String contentFormat = normalizeContentFormat(request.contentFormat());
        String sourceContent = request.content() == null ? "" : request.content();
        String content = "RICH".equals(contentFormat) ? RichTextSanitizer.sanitize(sourceContent) : sourceContent;
        if (content.isBlank()) throw new IllegalArgumentException("正文不能为空");
        String title = normalizeTitle(request.title(), content);
        String contactPhone = request.contactPhone() == null ? "" : request.contactPhone().trim();
        requireEnabled("SELECT COUNT(*) FROM categories WHERE id=? AND enabled=TRUE", request.categoryId(), "分类不存在或已停用");
        String categoryCode = jdbc.queryForObject("SELECT code FROM categories WHERE id=?", String.class, request.categoryId());
        String contactName = request.contactName() == null ? "" : request.contactName().trim();
        String addressText = "RESUME".equals(categoryCode) ? "" : (request.addressText() == null ? "" : request.addressText().trim());
        requireContactForPromotion(categoryCode, contactName);
        categoryFieldService.validateValues(request.categoryId(), request.extraData());
        ContentSafetyService.SafetyResult safety = contentSafetyService.check(title, content);
        if (!safety.passed()) throw new IllegalArgumentException(safety.message());
        String openid = jdbc.queryForObject("SELECT openid FROM users WHERE id=?", String.class, userId);
        WechatContentSecurityClient.TextCheck textCheck = postSecurityService.checkText(title, content, openid);
        if ("RISKY".equals(textCheck.status())) throw new IllegalArgumentException("内容未通过微信安全检测");
        String imagesJson = "RESUME".equals(categoryCode) ? "[]" : normalizeImages(request.imagesJson());
        String videoUrl = "RESUME".equals(categoryCode) ? null : normalizeVideoUrl(request.videoUrl());
        requireEnabled("SELECT COUNT(*) FROM sites WHERE id=? AND enabled=TRUE", request.siteId(), "站点不存在或已停用");
        Timestamp expireAt = PostValidityPolicy.expireAt(categoryCode);
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO posts(user_id,category_id,site_id,title,content,extra_data,contact_name,contact_phone,address_text,
                                      status,is_pinned,published_at,created_at,refresh_at,images_json,video_url,content_format,expire_at,security_status)
                    VALUES (?,?,?,?,?,?,?,?,?,'PENDING',FALSE,NULL,CURRENT_TIMESTAMP,NULL,?,?,?,?,?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, userId); ps.setLong(2, request.categoryId()); ps.setLong(3, request.siteId());
            ps.setString(4, title); ps.setString(5, content); ps.setString(6, request.extraData() == null ? "{}" : request.extraData());
            ps.setString(7, contactName); ps.setString(8, contactPhone); ps.setString(9, addressText);
            ps.setString(10, imagesJson); ps.setString(11, videoUrl); ps.setString(12, contentFormat); ps.setTimestamp(13, expireAt);
            ps.setString(14, textCheck.status());
            return ps;
        }, keyHolder);
        long postId = DbKeys.requireId(keyHolder);
        KeyHolder revisionKey = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO post_revisions(post_id,user_id,site_id,category_id,title,content,address_text,contact_name,contact_phone,
                                               images_json,video_url,content_format,review_status,created_at)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,'PENDING',CURRENT_TIMESTAMP)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, postId); ps.setLong(2, userId); ps.setLong(3, request.siteId()); ps.setLong(4, request.categoryId());
            ps.setString(5, title); ps.setString(6, content); ps.setString(7, addressText);
            ps.setString(8, contactName); ps.setString(9, contactPhone);
            ps.setString(10, imagesJson); ps.setString(11, videoUrl); ps.setString(12, contentFormat);
            return ps;
        }, revisionKey);
        Long revisionId = DbKeys.requireId(revisionKey);
        jdbc.update("UPDATE posts SET pending_revision_id=? WHERE id=?", revisionId, postId);
        postSecurityService.recordChecks(postId, imagesJson, openid, textCheck);
        boolean autoApproved = autoApproveService.tryApprove(postId, userId, revisionId, title, content,
                textCheck.status(), imagesJson, videoUrl);
        return ApiResponse.ok(new PostMutation(String.valueOf(postId), autoApproved ? "PUBLISHED" : "PENDING"));
    }


    @PutMapping("/posts/{id}")
    @Transactional
    public ApiResponse<PostMutation> update(@PathVariable long id, @RequestBody CreatePost request) {
        long userId = AuthContext.requireUserId();
        List<String> statuses = jdbc.query("SELECT status FROM posts WHERE id=?", (rs, n) -> rs.getString(1), id);
        if (statuses.isEmpty() || "DELETED".equals(statuses.get(0))) throw new IllegalArgumentException("信息不存在或已删除");
        Long owner = jdbc.queryForObject("SELECT user_id FROM posts WHERE id=?", Long.class, id);
        if (owner == null || owner.longValue() != userId) throw new IllegalArgumentException("只能编辑本人信息");

        String contentFormat = normalizeContentFormat(request.contentFormat());
        String sourceContent = request.content() == null ? "" : request.content();
        String content = "RICH".equals(contentFormat) ? RichTextSanitizer.sanitize(sourceContent) : sourceContent;
        if (content.isBlank()) throw new IllegalArgumentException("正文不能为空");
        String title = normalizeTitle(request.title(), content);
        String contactPhone = request.contactPhone() == null ? "" : request.contactPhone().trim();
        requireEnabled("SELECT COUNT(*) FROM categories WHERE id=? AND enabled=TRUE", request.categoryId(), "分类不存在或已停用");
        requireEnabled("SELECT COUNT(*) FROM sites WHERE id=? AND enabled=TRUE", request.siteId(), "站点不存在或已停用");
        String categoryCode = jdbc.queryForObject("SELECT code FROM categories WHERE id=?", String.class, request.categoryId());
        String contactName = request.contactName() == null ? "" : request.contactName().trim();
        String addressText = "RESUME".equals(categoryCode) ? "" : (request.addressText() == null ? "" : request.addressText().trim());
        requireContactForPromotion(categoryCode, contactName);
        categoryFieldService.validateValues(request.categoryId(), request.extraData());
        ContentSafetyService.SafetyResult safety = contentSafetyService.check(title, content);
        if (!safety.passed()) throw new IllegalArgumentException(safety.message());
        String openid = jdbc.queryForObject("SELECT openid FROM users WHERE id=?", String.class, userId);
        WechatContentSecurityClient.TextCheck textCheck = postSecurityService.checkText(title, content, openid);
        if ("RISKY".equals(textCheck.status())) throw new IllegalArgumentException("内容未通过微信安全检测");
        String imagesJson = "RESUME".equals(categoryCode) ? "[]" : normalizeImages(request.imagesJson());
        String videoUrl = "RESUME".equals(categoryCode) ? null : normalizeVideoUrl(request.videoUrl());

        KeyHolder revisionKey = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO post_revisions(post_id,user_id,site_id,category_id,title,content,address_text,contact_name,contact_phone,
                                               images_json,video_url,content_format,review_status,created_at)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,'PENDING',CURRENT_TIMESTAMP)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, id); ps.setLong(2, userId); ps.setLong(3, request.siteId()); ps.setLong(4, request.categoryId());
            ps.setString(5, title); ps.setString(6, content); ps.setString(7, addressText);
            ps.setString(8, contactName); ps.setString(9, contactPhone);
            ps.setString(10, imagesJson); ps.setString(11, videoUrl); ps.setString(12, contentFormat);
            return ps;
        }, revisionKey);
        long revisionId = DbKeys.requireId(revisionKey);
        int changed = jdbc.update("""
                UPDATE posts SET category_id=?,site_id=?,title=?,content=?,extra_data=?,contact_name=?,contact_phone=?,address_text=?,
                       images_json=?,video_url=?,content_format=?,status='PENDING',security_status=?,
                       published_at=NULL,refresh_at=NULL,expire_at=NULL,published_revision_id=NULL,pending_revision_id=?
                WHERE id=? AND user_id=? AND status<>'DELETED'
                """, request.categoryId(), request.siteId(), title, content,
                request.extraData() == null ? "{}" : request.extraData(), contactName, contactPhone, addressText,
                imagesJson, videoUrl, contentFormat, textCheck.status(), revisionId, id, userId);
        if (changed == 0) throw new IllegalArgumentException("信息状态已变化，请刷新后重试");
        postSecurityService.recordChecks(id, imagesJson, openid, textCheck);
        boolean autoApproved = autoApproveService.tryApprove(id, userId, revisionId, title, content,
                textCheck.status(), imagesJson, videoUrl);
        jdbc.update("INSERT INTO audit_logs(actor_id,action,target_type,target_id,detail,created_at) VALUES (?,'POST_UPDATE','POST',?,?,CURRENT_TIMESTAMP)",
                userId, id, JsonDetails.of("auto", autoApproved));
        return ApiResponse.ok(new PostMutation(String.valueOf(id), autoApproved ? "PUBLISHED" : "PENDING"));
    }

    @DeleteMapping("/posts/{id}")
    @Transactional
    public ApiResponse<Void> delete(@PathVariable long id) {
        long userId = AuthContext.requireUserId();
        int changed = jdbc.update("UPDATE posts SET status='DELETED',pending_revision_id=NULL WHERE id=? AND user_id=? AND status<>'DELETED'", id, userId);
        if (changed == 0) throw new IllegalArgumentException("信息不存在、已删除或无权操作");
        jdbc.update("UPDATE pin_entitlements SET status='CANCELLED',cancelled_at=CURRENT_TIMESTAMP,cancel_reason='用户删除' WHERE post_id=? AND status='ACTIVE'", id);
        jdbc.update("INSERT INTO audit_logs(actor_id,action,target_type,target_id,detail,created_at) VALUES (?,'POST_DELETE','POST',?,'{}',CURRENT_TIMESTAMP)", userId, id);
        return ApiResponse.ok(null);
    }

    private static String normalizeTitle(String raw, String content) {
        String title = raw == null ? "" : raw.trim();
        if (!title.isBlank()) return title.length() > 60 ? title.substring(0, 60) : title;
        String plain = content == null ? "" : content.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
        if (plain.isBlank()) return "信息";
        return plain.length() > 30 ? plain.substring(0, 30) : plain;
    }

    @PostMapping("/admin/posts/{id}/review")
    @Transactional
    public ApiResponse<PostMutation> review(@PathVariable long id, @RequestBody ReviewRequest request) {
        AuthContext.requireAdmin();
        Long pendingRevision = jdbc.queryForObject("SELECT pending_revision_id FROM posts WHERE id=?", Long.class, id);
        if (pendingRevision == null) throw new IllegalArgumentException("没有待审核版本");
        if (Boolean.TRUE.equals(request.approved())) {
            String categoryCode = jdbc.queryForObject("SELECT c.code FROM post_revisions pr JOIN categories c ON c.id=pr.category_id WHERE pr.id=?", String.class, pendingRevision);
            Timestamp expireAt = PostValidityPolicy.expireAt(categoryCode);
            jdbc.update("""
                    UPDATE posts SET status='PUBLISHED',published_at=CURRENT_TIMESTAMP,refresh_at=CURRENT_TIMESTAMP,
                           expire_at=?,published_revision_id=?,pending_revision_id=NULL
                    WHERE id=?
                    """, expireAt, pendingRevision, id);
            jdbc.update("UPDATE post_revisions SET review_status='APPROVED',review_reason=? WHERE id=?", request.reason(), pendingRevision);
        } else {
            jdbc.update("UPDATE posts SET status='REJECTED',pending_revision_id=NULL WHERE id=?", id);
            jdbc.update("UPDATE post_revisions SET review_status='REJECTED',review_reason=? WHERE id=?", request.reason(), pendingRevision);
        }
        jdbc.update("INSERT INTO audit_logs(actor_id,action,target_type,target_id,detail,created_at) VALUES (?,?,?,?,?,CURRENT_TIMESTAMP)", actorId(), Boolean.TRUE.equals(request.approved()) ? "REVIEW_APPROVE" : "REVIEW_REJECT", "POST", id, JsonDetails.note(request.reason()));
        return ApiResponse.ok(new PostMutation(String.valueOf(id), Boolean.TRUE.equals(request.approved()) ? "PUBLISHED" : "REJECTED"));
    }

    @PostMapping("/admin/posts/{id}/offline")
    @Transactional
    public ApiResponse<PostMutation> offline(@PathVariable long id, @RequestBody(required = false) ReasonRequest request) {
        AuthContext.requireAdmin();
        jdbc.update("UPDATE posts SET status='OFFLINE' WHERE id=?", id);
        jdbc.update("UPDATE pin_entitlements SET status='CANCELLED',cancelled_at=CURRENT_TIMESTAMP,cancel_reason=? WHERE post_id=? AND status='ACTIVE'", request == null ? "管理员下架" : request.reason(), id);
        jdbc.update("INSERT INTO audit_logs(actor_id,action,target_type,target_id,detail,created_at) VALUES (?,'POST_OFFLINE','POST',?,?,CURRENT_TIMESTAMP)", actorId(), id, JsonDetails.note(request == null ? "管理员下架" : request.reason()));
        return ApiResponse.ok(new PostMutation(String.valueOf(id), "OFFLINE"));
    }

    private String normalizeContentFormat(String raw) {
        if (raw == null || raw.isBlank()) return "PLAIN";
        String value = raw.trim().toUpperCase();
        if (!value.equals("PLAIN") && !value.equals("RICH")) throw new IllegalArgumentException("内容格式不合法");
        return value;
    }

    private String normalizeImages(String raw) {
        if (raw == null || raw.isBlank()) return "[]";
        try {
            JsonNode node = objectMapper.readTree(raw);
            if (!node.isArray()) throw new IllegalArgumentException("图片列表格式不正确");
            if (node.size() > 6) throw new IllegalArgumentException("最多上传 6 张图片");
            ArrayNode result = objectMapper.createArrayNode();
            for (JsonNode item : node) {
                if (!item.isTextual() || item.asText().isBlank()) throw new IllegalArgumentException("图片地址不合法");
                String url = item.asText().trim();
                if (!url.startsWith("/uploads/") && !url.startsWith("https://") && !url.startsWith("http://")) {
                    throw new IllegalArgumentException("图片地址不合法");
                }
                result.add(url);
            }
            return objectMapper.writeValueAsString(result);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("图片列表格式不正确");
        }
    }

    private String normalizeVideoUrl(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String value = raw.trim();
        if (!value.startsWith("/uploads/") && !value.startsWith("https://") && !value.startsWith("http://")) {
            throw new IllegalArgumentException("视频地址不合法");
        }
        return value;
    }

    private static void requireContactForPromotion(String categoryCode, String contactName) {
        if ("PROMOTION".equals(categoryCode) && (contactName == null || contactName.isBlank())) {
            throw new IllegalArgumentException("请填写联系人");
        }
    }

    private long actorId() {
        Long userId = AuthContext.userIdOrNull();
        return userId == null ? 1L : userId;
    }

    private void requireEnabled(String sql, long value, String message) {
        if (jdbc.queryForObject(sql, Integer.class, value) == 0) throw new IllegalArgumentException(message);
    }

    public record CreatePost(Long userId, long siteId, long categoryId, String title, String content, String addressText,
                             String contactName, String contactPhone, String imagesJson, String videoUrl, String contentFormat, String extraData) {}
    public record ReviewRequest(Boolean approved, String reason) {}
    public record ReasonRequest(String reason) {}
    public record PostMutation(String postId, String status) {}
}

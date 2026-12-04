package com.garment.recruit.admin;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

@Service
public class CertificationService {
    private final JdbcTemplate jdbc;
    private final AdminAuditService audit;

    public CertificationService(JdbcTemplate jdbc, AdminAuditService audit) {
        this.jdbc = jdbc;
        this.audit = audit;
    }

    @Transactional
    public void submit(long userId, SubmitRequest request) {
        String type = normalizeType(request == null ? null : request.type());
        validate(type, request);
        Integer existing = jdbc.queryForObject("SELECT COUNT(*) FROM user_certifications WHERE user_id=? AND type=? AND status IN ('PENDING','APPROVED')",
                Integer.class, userId, type);
        if (existing != null && existing > 0) throw new IllegalArgumentException("该类型认证已提交或已通过");
        jdbc.update("""
                INSERT INTO user_certifications(user_id,type,status,real_name,id_no,id_front_url,id_back_url,company_name,credit_code,
                  license_url,legal_person,factory_name,factory_address,factory_photos_json,contact_phone,field_visit,created_at)
                VALUES (?,?,'PENDING',?,?,?,?,?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP)
                """,
                userId, type, request.realName(), request.idNo(), request.idFrontUrl(), request.idBackUrl(),
                request.companyName(), request.creditCode(), request.licenseUrl(), request.legalPerson(),
                request.factoryName(), request.factoryAddress(), request.factoryPhotosJson() == null ? "[]" : request.factoryPhotosJson(),
                request.contactPhone(), Boolean.TRUE.equals(request.fieldVisit()));
    }

    public List<MyCertification> mine(long userId) {
        return jdbc.query("""
                SELECT id,type,status,reject_reason,expire_at,created_at,reviewed_at
                FROM user_certifications WHERE user_id=? ORDER BY id DESC LIMIT 30
                """, (rs, rowNum) -> new MyCertification(
                rs.getLong("id"), rs.getString("type"), rs.getString("status"), rs.getString("reject_reason"),
                iso(rs.getTimestamp("expire_at")), iso(rs.getTimestamp("created_at")), iso(rs.getTimestamp("reviewed_at"))), userId);
    }

    public List<AdminCertification> adminList(String status) {
        String base = """
                SELECT c.id,c.user_id,c.type,c.status,c.real_name,c.company_name,c.factory_name,c.factory_address,
                       c.contact_phone,c.created_at,c.expire_at,c.reject_reason,c.id_front_url,c.id_back_url,
                       c.license_url,c.factory_photos_json,c.credit_code,c.legal_person,c.field_visit,
                       u.nickname,u.openid
                FROM user_certifications c JOIN users u ON u.id=c.user_id
                """;
        if (status == null || status.isBlank()) {
            return jdbc.query(base + " ORDER BY c.id DESC LIMIT 100", (rs, rowNum) -> mapAdmin(rs));
        }
        return jdbc.query(base + " WHERE c.status=? ORDER BY c.id DESC LIMIT 100", (rs, rowNum) -> mapAdmin(rs), status);
    }

    @Transactional
    public void review(long certificationId, long adminId, boolean approved, String note) {
        List<CertState> states = jdbc.query("SELECT user_id,status FROM user_certifications WHERE id=?",
                (rs, rowNum) -> new CertState(rs.getLong("user_id"), rs.getString("status")), certificationId);
        if (states.isEmpty()) throw new IllegalArgumentException("认证记录不存在");
        CertState state = states.get(0);
        if (!"PENDING".equals(state.status())) throw new IllegalArgumentException("认证已处理");
        String status = approved ? "APPROVED" : "REJECTED";
        Timestamp expireAt = approved ? Timestamp.from(Instant.now().plus(365, ChronoUnit.DAYS)) : null;
        jdbc.update("UPDATE user_certifications SET status=?,reviewed_by=?,reviewed_at=CURRENT_TIMESTAMP,reject_reason=?,expire_at=? WHERE id=?",
                status, adminId, approved ? null : note, expireAt, certificationId);
        recomputeBadges(state.userId());
        audit.log(adminId, approved ? "CERT_APPROVE" : "CERT_REJECT", "USER", state.userId(),
                Map.of("certificationId", certificationId, "note", note == null ? "" : note));
    }

    public void recomputeBadges(long userId) {
        List<String> types = jdbc.query("""
                SELECT type FROM user_certifications
                WHERE user_id=? AND status='APPROVED' AND (expire_at IS NULL OR expire_at>CURRENT_TIMESTAMP)
                ORDER BY CASE type WHEN 'FACTORY' THEN 1 WHEN 'ENTERPRISE' THEN 2 ELSE 3 END, id DESC
                """, (rs, rowNum) -> rs.getString(1), userId);
        jdbc.update("UPDATE users SET cert_badges=? WHERE id=?", types.isEmpty() ? null : String.join(",", types), userId);
    }

    private void validate(String type, SubmitRequest request) {
        if (request == null) throw new IllegalArgumentException("认证资料不能为空");
        if ("REAL_NAME".equals(type)) {
            require(request.realName(), "请填写真实姓名");
            require(request.idNo(), "请填写身份证号");
            require(request.contactPhone(), "请填写联系电话");
        } else if ("ENTERPRISE".equals(type)) {
            require(request.companyName(), "请填写企业名称");
            require(request.creditCode(), "请填写统一社会信用代码");
            require(request.licenseUrl(), "请上传营业执照");
            require(request.contactPhone(), "请填写联系电话");
        } else {
            require(request.factoryName(), "请填写工厂名称");
            require(request.factoryAddress(), "请填写工厂地址");
            require(request.contactPhone(), "请填写联系电话");
        }
    }

    private String normalizeType(String raw) {
        if (raw == null) throw new IllegalArgumentException("请选择认证类型");
        String type = raw.trim().toUpperCase();
        if (!type.equals("REAL_NAME") && !type.equals("ENTERPRISE") && !type.equals("FACTORY")) {
            throw new IllegalArgumentException("认证类型不合法");
        }
        return type;
    }

    private static void require(String value, String message) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(message);
    }

    private AdminCertification mapAdmin(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new AdminCertification(
                rs.getLong("id"), rs.getLong("user_id"), rs.getString("nickname"), rs.getString("openid"),
                rs.getString("type"), rs.getString("status"), rs.getString("real_name"), rs.getString("company_name"),
                rs.getString("factory_name"), rs.getString("factory_address"), rs.getString("contact_phone"),
                rs.getString("id_front_url"), rs.getString("id_back_url"), rs.getString("license_url"),
                rs.getString("factory_photos_json"), rs.getString("credit_code"), rs.getString("legal_person"),
                rs.getBoolean("field_visit"), iso(rs.getTimestamp("created_at")), iso(rs.getTimestamp("expire_at")),
                rs.getString("reject_reason"));
    }

    private static String iso(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant().toString();
    }

    public record SubmitRequest(String type, String realName, String idNo, String idFrontUrl, String idBackUrl,
                                String companyName, String creditCode, String licenseUrl, String legalPerson,
                                String factoryName, String factoryAddress, String factoryPhotosJson,
                                String contactPhone, Boolean fieldVisit) {}
    public record MyCertification(long id, String type, String status, String rejectReason, String expireAt, String createdAt, String reviewedAt) {}
    public record AdminCertification(long id, long userId, String nickname, String openid, String type, String status,
                                     String realName, String companyName, String factoryName, String factoryAddress,
                                     String contactPhone, String idFrontUrl, String idBackUrl, String licenseUrl,
                                     String factoryPhotosJson, String creditCode, String legalPerson, boolean fieldVisit,
                                     String createdAt, String expireAt, String rejectReason) {}
    private record CertState(long userId, String status) {}
}

package com.garment.recruit.auth;

import com.garment.recruit.common.DbKeys;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;

@Service
public class AuthService {
    private final JdbcTemplate jdbc;
    private final WechatAuthClient wechat;
    private final JwtService jwt;

    public AuthService(JdbcTemplate jdbc, WechatAuthClient wechat, JwtService jwt) {
        this.jdbc = jdbc;
        this.wechat = wechat;
        this.jwt = jwt;
    }

    public LoginResult login(String code) {
        if (code == null || code.isBlank()) throw AuthException.badRequest("缺少微信登录 code");
        WechatAuthClient.Session session = wechat.code2Session(code);
        User user = findOrCreate(session);
        if (!"ACTIVE".equals(user.status())) throw AuthException.forbidden("账号已被禁用");
        jdbc.update("UPDATE users SET last_login_at=CURRENT_TIMESTAMP, updated_at=CURRENT_TIMESTAMP, unionid=COALESCE(?,unionid) WHERE id=?",
                session.unionid(), Long.parseLong(user.id()));
        user = findById(Long.parseLong(user.id()));
        String token = jwt.issue(Long.parseLong(user.id()), user.openid());
        boolean needPhone = user.phone() == null || user.phone().isBlank();
        return new LoginResult(token, user, needPhone);
    }

    public User bindPhone(long userId, String code, String devPhone) {
        String phone;
        if (wechat.isDevFallback()) {
            phone = normalizePhone(devPhone);
            if (phone == null) phone = "13800000000";
        } else {
            phone = wechat.phoneNumber(code);
        }
        int updated = jdbc.update("UPDATE users SET phone=?, updated_at=CURRENT_TIMESTAMP WHERE id=?", phone, userId);
        if (updated == 0) throw AuthException.unauthorized("用户不存在，请重新登录");
        return findById(userId);
    }

    public User me(long userId) {
        return findById(userId);
    }

    private User findOrCreate(WechatAuthClient.Session session) {
        User existing = findByOpenid(session.openid());
        if (existing != null) return existing;
        try {
            KeyHolder keyHolder = new GeneratedKeyHolder();
            jdbc.update(connection -> {
                PreparedStatement ps = connection.prepareStatement(
                        "INSERT INTO users(openid,nickname,status,unionid,created_at,updated_at) VALUES (?,?,'ACTIVE',?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",
                        Statement.RETURN_GENERATED_KEYS);
                ps.setString(1, session.openid());
                ps.setString(2, "微信用户");
                ps.setString(3, session.unionid());
                return ps;
            }, keyHolder);
            Number key = DbKeys.requireId(keyHolder);
            if (key == null) throw new IllegalStateException("用户创建失败");
            return findById(key.longValue());
        } catch (DuplicateKeyException duplicate) {
            User user = findByOpenid(session.openid());
            if (user == null) throw new IllegalStateException("用户创建失败");
            return user;
        }
    }

    private User findByOpenid(String openid) {
        List<User> users = jdbc.query(
                "SELECT u.id,u.openid,u.nickname,u.phone,u.avatar_url,u.status,(SELECT m.role FROM merchant_accounts m WHERE m.phone=u.phone AND m.enabled=TRUE) merchant_role FROM users u WHERE u.openid=?",
                (rs, rowNum) -> new User(
                        String.valueOf(rs.getLong("id")),
                        rs.getString("openid"),
                        rs.getString("nickname"),
                        rs.getString("phone"),
                        rs.getString("avatar_url"),
                        rs.getString("status"),
                        rs.getString("merchant_role")),
                openid);
        return users.isEmpty() ? null : users.get(0);
    }

    private User findById(long userId) {
        List<User> users = jdbc.query(
                "SELECT u.id,u.openid,u.nickname,u.phone,u.avatar_url,u.status,(SELECT m.role FROM merchant_accounts m WHERE m.phone=u.phone AND m.enabled=TRUE) merchant_role FROM users u WHERE u.id=?",
                (rs, rowNum) -> new User(
                        String.valueOf(rs.getLong("id")),
                        rs.getString("openid"),
                        rs.getString("nickname"),
                        rs.getString("phone"),
                        rs.getString("avatar_url"),
                        rs.getString("status"),
                        rs.getString("merchant_role")),
                userId);
        if (users.isEmpty()) throw AuthException.unauthorized("用户不存在，请重新登录");
        return users.get(0);
    }

    private static String normalizePhone(String phone) {
        if (phone == null) return null;
        String digits = phone.replaceAll("\\D", "");
        return digits.length() == 11 ? digits : null;
    }

    public record LoginResult(String token, User user, boolean needPhone) {}

    public record User(String id, String openid, String nickname, String phone, String avatarUrl, String status, String merchantRole) {}
}

package com.garment.recruit.admin;

import com.garment.recruit.auth.AuthException;
import com.garment.recruit.auth.JwtService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AdminAuthService {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AdminAuthService(JdbcTemplate jdbc, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public LoginResult login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw AuthException.badRequest("请输入管理员账号和密码");
        }
        List<AdminUser> admins = jdbc.query(
                "SELECT id,username,role,status FROM admin_users WHERE username=?",
                (rs, rowNum) -> new AdminUser(rs.getLong("id"), rs.getString("username"), rs.getString("role"), rs.getString("status")),
                username.trim());
        if (admins.isEmpty()) throw AuthException.unauthorized("账号或密码错误");
        AdminUser admin = admins.get(0);
        if (!"ACTIVE".equals(admin.status())) throw AuthException.forbidden("管理员账号已停用");
        String hash = jdbc.queryForObject("SELECT password_hash FROM admin_users WHERE id=?", String.class, admin.id());
        if (hash == null || !passwordEncoder.matches(password, hash)) {
            throw AuthException.unauthorized("账号或密码错误");
        }
        jdbc.update("UPDATE admin_users SET last_login_at=CURRENT_TIMESTAMP WHERE id=?", admin.id());
        String token = jwtService.issueAdmin(admin.id(), admin.username(), admin.role());
        return new LoginResult(token, admin);
    }

    public AdminUser me(long adminId) {
        List<AdminUser> admins = jdbc.query(
                "SELECT id,username,role,status FROM admin_users WHERE id=?",
                (rs, rowNum) -> new AdminUser(rs.getLong("id"), rs.getString("username"), rs.getString("role"), rs.getString("status")),
                adminId);
        if (admins.isEmpty()) throw AuthException.unauthorized("管理员不存在");
        return admins.get(0);
    }

    public record AdminUser(long id, String username, String role, String status) {}
    public record LoginResult(String token, AdminUser admin) {}
}

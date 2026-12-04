package com.garment.recruit.admin;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Arrays;

@Component
public class AdminBootstrap implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;
    private final String bossUsername;
    private final String bossPassword;
    private final String opsUsername;
    private final String opsPassword;

    public AdminBootstrap(
            JdbcTemplate jdbc,
            PasswordEncoder passwordEncoder,
            Environment environment,
            @Value("${app.admin.boss-username:}") String bossUsername,
            @Value("${app.admin.boss-password:}") String bossPassword,
            @Value("${app.admin.ops-username:}") String opsUsername,
            @Value("${app.admin.ops-password:}") String opsPassword) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
        this.bossUsername = bossUsername;
        this.bossPassword = bossPassword;
        this.opsUsername = opsUsername;
        this.opsPassword = opsPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        boolean dev = Arrays.stream(environment.getActiveProfiles())
                .anyMatch(profile -> profile.equals("dev") || profile.equals("docker-dev"));
        if (dev) {
            createIfAbsent(firstNonBlank(bossUsername, "admin"), firstNonBlank(bossPassword, "admin123"), "ADMIN");
            createIfAbsent(firstNonBlank(opsUsername, "ops"), firstNonBlank(opsPassword, "ops123"), "OPS");
            return;
        }
        boolean created = false;
        if (!bossUsername.isBlank() && !bossPassword.isBlank()) {
            created |= createIfAbsent(bossUsername, bossPassword, "ADMIN");
        }
        if (!opsUsername.isBlank() && !opsPassword.isBlank()) {
            created |= createIfAbsent(opsUsername, opsPassword, "OPS");
        }
        if (!created) {
            log.warn("未配置生产管理员账号。请设置 ADMIN_USERNAME/ADMIN_PASSWORD 和 OPS_USERNAME/OPS_PASSWORD。");
        }
    }

    private boolean createIfAbsent(String username, String password, String role) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) return false;
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM admin_users WHERE username=?", Integer.class, username);
        if (count != null && count > 0) return false;
        jdbc.update("INSERT INTO admin_users(username,password_hash,role,status,created_at) VALUES (?,?,?,'ACTIVE',CURRENT_TIMESTAMP)",
                username, passwordEncoder.encode(password), role);
        if ("dev".equals(environment.getActiveProfiles().length > 0 ? environment.getActiveProfiles()[0] : "")
                || "docker-dev".equals(environment.getActiveProfiles().length > 0 ? environment.getActiveProfiles()[0] : "")) {
            log.warn("已创建开发管理员账号 {}（角色 {}）；生产环境请使用环境变量配置强密码。", username, role);
        } else {
            log.info("已创建管理员账号 {}（角色 {}）。", username, role);
        }
        return true;
    }

    private static String firstNonBlank(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}

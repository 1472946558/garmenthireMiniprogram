package com.garment.recruit.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

@Component
public class JwtService {
    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    private final ObjectMapper mapper;
    private final byte[] secret;
    private final long ttlSeconds;

    public JwtService(
            ObjectMapper mapper,
            @Value("${app.auth.jwt-secret:}") String configuredSecret,
            @Value("${app.auth.token-ttl-seconds:604800}") long ttlSeconds) {
        this.mapper = mapper;
        this.ttlSeconds = Math.max(60, ttlSeconds);
        if (configuredSecret == null || configuredSecret.isBlank()) {
            byte[] random = new byte[32];
            new SecureRandom().nextBytes(random);
            this.secret = random;
            log.warn("JWT_SECRET 未配置，已生成随机开发密钥；服务重启后旧 token 会失效。生产环境必须配置 JWT_SECRET。");
        } else {
            this.secret = configuredSecret.getBytes(StandardCharsets.UTF_8);
        }
    }

    public String issue(long userId, String openid) {
        return issueToken(userId, openid, "USER", "USER");
    }

    public String issueAdmin(long adminId, String username, String role) {
        return issueToken(adminId, username, "ADMIN", role);
    }

    private String issueToken(long subjectId, String displayName, String subjectType, String role) {
        try {
            long now = Instant.now().getEpochSecond();
            ObjectNode header = mapper.createObjectNode();
            header.put("alg", "HS256");
            header.put("typ", "JWT");
            ObjectNode payload = mapper.createObjectNode();
            payload.put("sub", String.valueOf(subjectId));
            payload.put("openid", displayName == null ? "" : displayName);
            payload.put("subjectType", subjectType);
            payload.put("role", role);
            payload.put("iat", now);
            payload.put("exp", now + ttlSeconds);
            String signingInput = encode(mapper.writeValueAsBytes(header)) + "." + encode(mapper.writeValueAsBytes(payload));
            return signingInput + "." + encode(hmac(signingInput));
        } catch (Exception e) {
            throw new IllegalStateException("无法签发登录凭证", e);
        }
    }

    public Principal parse(String token) {
        if (token == null || token.isBlank()) return null;
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) return null;
            String signingInput = parts[0] + "." + parts[1];
            byte[] expected = hmac(signingInput);
            byte[] actual = Base64.getUrlDecoder().decode(parts[2]);
            if (!MessageDigest.isEqual(expected, actual)) return null;
            JsonNode payload = mapper.readTree(Base64.getUrlDecoder().decode(parts[1]));
            long expiresAt = payload.path("exp").asLong(0);
            if (expiresAt <= Instant.now().getEpochSecond()) return null;
            String subject = payload.path("sub").asText(null);
            if (subject == null || subject.isBlank()) return null;
            return new Principal(Long.parseLong(subject), payload.path("openid").asText(""), expiresAt,
                    payload.path("subjectType").asText("USER"), payload.path("role").asText("USER"));
        } catch (Exception e) {
            return null;
        }
    }

    private byte[] hmac(String input) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret, "HmacSHA256"));
        return mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
    }

    private static String encode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public record Principal(long userId, String openid, long expiresAt, String subjectType, String role) {
        public boolean isUser() { return "USER".equals(subjectType); }
        public boolean isAdmin() { return "ADMIN".equals(subjectType) || "OPS".equals(subjectType); }
        public boolean isSuperAdmin() { return "ADMIN".equals(subjectType) && "ADMIN".equals(role); }
    }
}

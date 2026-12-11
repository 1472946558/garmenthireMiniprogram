package com.garment.recruit.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;

@Component
public class WechatContentSecurityClient {
    private static final Logger log = LoggerFactory.getLogger(WechatContentSecurityClient.class);

    private final String appId;
    private final String appSecret;
    private final boolean enabled;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    private volatile String accessToken;
    private volatile long accessTokenExpiresAt;

    public WechatContentSecurityClient(
            @Value("${app.wechat.app-id:}") String appId,
            @Value("${app.wechat.app-secret:}") String appSecret,
            @Value("${app.wechat.content-security-enabled:false}") boolean enabled,
            ObjectMapper objectMapper) {
        this.appId = appId == null ? "" : appId.trim();
        this.appSecret = appSecret == null ? "" : appSecret.trim();
        this.enabled = enabled && !this.appId.isBlank() && !this.appSecret.isBlank();
        this.objectMapper = objectMapper;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public TextCheck checkText(String content, String openid) {
        if (!enabled) return new TextCheck("DISABLED", null, null, "微信内容安全未启用");
        if (content == null || content.isBlank()) return new TextCheck("PASS", "pass", "100", "empty");
        String token = accessToken();
        if (token == null) return new TextCheck("ERROR", null, null, "access_token unavailable");
        try {
            String payload = objectMapper.writeValueAsString(Map.of(
                    "content", content,
                    "version", 2,
                    "scene", 3,
                    "openid", openid == null ? "" : openid));
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.weixin.qq.com/wxa/msg_sec_check?access_token=" + token))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode node = objectMapper.readTree(response.body());
            int errcode = node.path("errcode").asInt(-1);
            if (errcode != 0) {
                log.warn("WeChat msgSecCheck error: errcode={} errmsg={}", errcode, node.path("errmsg").asText());
                return new TextCheck("ERROR", null, null, "errcode=" + errcode);
            }
            String suggest = node.path("result").path("suggest").asText("review");
            String label = node.path("result").path("label").asText("");
            String detail = node.path("detail").toString();
            return new TextCheck(status(suggest), suggest, label, detail);
        } catch (Exception e) {
            log.warn("WeChat msgSecCheck request failed: {}", e.getMessage());
            return new TextCheck("ERROR", null, null, "request failed");
        }
    }

    public MediaCheck checkMedia(String mediaUrl, String openid) {
        if (!enabled) return new MediaCheck(null, "MANUAL", "微信内容安全未启用");
        if (mediaUrl == null || !(mediaUrl.startsWith("https://") || mediaUrl.startsWith("http://"))) {
            return new MediaCheck(null, "ERROR", "media url must be absolute");
        }
        String token = accessToken();
        if (token == null) return new MediaCheck(null, "ERROR", "access_token unavailable");
        try {
            String payload = objectMapper.writeValueAsString(Map.of(
                    "media_url", mediaUrl,
                    "media_type", 2,
                    "version", 2,
                    "scene", 3,
                    "openid", openid == null ? "" : openid));
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.weixin.qq.com/wxa/media_check_async?access_token=" + token))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode node = objectMapper.readTree(response.body());
            int errcode = node.path("errcode").asInt(-1);
            if (errcode != 0) {
                log.warn("WeChat mediaCheckAsync error: errcode={} errmsg={}", errcode, node.path("errmsg").asText());
                return new MediaCheck(null, "ERROR", "errcode=" + errcode);
            }
            return new MediaCheck(node.path("trace_id").asText(null), "PENDING", "submitted");
        } catch (Exception e) {
            log.warn("WeChat mediaCheckAsync request failed: {}", e.getMessage());
            return new MediaCheck(null, "ERROR", "request failed");
        }
    }

    public boolean verifyCallbackSignature(String token, String signature, String timestamp, String nonce) {
        if (token == null || token.isBlank()) return true;
        if (signature == null || timestamp == null || nonce == null) return false;
        try {
            String[] parts = {token, timestamp, nonce};
            Arrays.sort(parts);
            String raw = String.join("", parts);
            byte[] digest = MessageDigest.getInstance("SHA-1").digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) hex.append(String.format("%02x", b));
            return hex.toString().equalsIgnoreCase(signature);
        } catch (Exception e) {
            return false;
        }
    }

    private synchronized String accessToken() {
        if (accessToken != null && Instant.now().getEpochSecond() < accessTokenExpiresAt - 60) return accessToken;
        try {
            String url = "https://api.weixin.qq.com/cgi-bin/token?grant_type=client_credential&appid="
                    + URLEncoder.encode(appId, StandardCharsets.UTF_8)
                    + "&secret=" + URLEncoder.encode(appSecret, StandardCharsets.UTF_8);
            HttpRequest request = HttpRequest.newBuilder(URI.create(url)).GET().build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode node = objectMapper.readTree(response.body());
            String token = node.path("access_token").asText(null);
            if (token == null || token.isBlank()) {
                log.warn("WeChat access_token unavailable: errcode={} errmsg={}", node.path("errcode").asInt(), node.path("errmsg").asText());
                return null;
            }
            accessToken = token;
            accessTokenExpiresAt = Instant.now().getEpochSecond() + Math.max(300, node.path("expires_in").asLong(7200));
            return token;
        } catch (Exception e) {
            log.warn("WeChat access_token request failed: {}", e.getMessage());
            return null;
        }
    }

    private static String status(String suggest) {
        if ("pass".equalsIgnoreCase(suggest)) return "PASS";
        if ("risky".equalsIgnoreCase(suggest)) return "RISKY";
        return "REVIEW";
    }

    public record TextCheck(String status, String suggest, String label, String detail) {}
    public record MediaCheck(String traceId, String status, String detail) {}
}

package com.garment.recruit.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.util.Arrays;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

@Component
public class WechatAuthClient {
    private static final Logger log = LoggerFactory.getLogger(WechatAuthClient.class);

    private final String appId;
    private final String appSecret;
    private final boolean devFallback;
    private final RestClient rest;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    private volatile String accessToken;
    private volatile long accessTokenExpiresAt;

    public WechatAuthClient(
            @Value("${app.wechat.app-id:}") String appId,
            @Value("${app.wechat.app-secret:}") String appSecret,
            Environment environment,
            ObjectMapper objectMapper) {
        this.appId = appId == null ? "" : appId.trim();
        this.appSecret = appSecret == null ? "" : appSecret.trim();
        boolean devProfile = Arrays.stream(environment.getActiveProfiles())
                .anyMatch(profile -> profile.equals("dev") || profile.equals("docker-dev"));
        this.devFallback = devProfile && (this.appId.isBlank() || this.appSecret.isBlank());
        this.rest = RestClient.builder()
                .requestFactory(new SimpleClientHttpRequestFactory())
                .baseUrl("https://api.weixin.qq.com")
                .build();
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    }

    public boolean isDevFallback() {
        return devFallback;
    }

    public Session code2Session(String code) {
        if (code == null || code.isBlank()) throw AuthException.badRequest("缺少微信登录 code");
        if (devFallback) {
            return new Session(devOpenId(code), null, null);
        }
        if (appId.isBlank() || appSecret.isBlank()) {
            throw new AuthException(HttpStatus.SERVICE_UNAVAILABLE, "微信登录未配置 AppID/AppSecret");
        }
        try {
            String body = rest.get()
                    .uri(uri -> uri.path("/sns/jscode2session")
                            .queryParam("appid", appId)
                            .queryParam("secret", appSecret)
                            .queryParam("js_code", code)
                            .queryParam("grant_type", "authorization_code")
                            .build())
                    .header("User-Agent", "Mozilla/5.0 (compatible; GarmentRecruit/1.0)")
                    .retrieve()
                    .body(String.class);
            JsonNode node = readJson(body);
            if (node == null) throw AuthException.upstream("微信登录返回为空");
            int errcode = node.path("errcode").asInt(0);
            if (errcode != 0) {
                throw AuthException.badRequest("微信登录失败：" + node.path("errmsg").asText("未知错误"));
            }
            String openid = node.path("openid").asText(null);
            if (openid == null || openid.isBlank()) throw AuthException.upstream("微信登录未返回 openid");
            return new Session(openid, node.path("session_key").asText(null), node.path("unionid").asText(null));
        } catch (AuthException e) {
            throw e;
        } catch (Exception e) {
            log.warn("WeChat code2Session failed", e);
            throw AuthException.upstream("微信登录服务暂不可用");
        }
    }

    public String phoneNumber(String code) {
        if (code == null || code.isBlank()) throw AuthException.badRequest("缺少手机号授权 code");
        if (devFallback) return "13800000000";
        if (appId.isBlank() || appSecret.isBlank()) {
            throw new AuthException(HttpStatus.SERVICE_UNAVAILABLE, "手机号授权未配置 AppID/AppSecret");
        }
        try {
            String token = accessToken();
            HttpRequest request = HttpRequest.newBuilder(
                            URI.create("https://api.weixin.qq.com/wxa/business/getuserphonenumber?access_token=" + token))
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "Mozilla/5.0 (compatible; GarmentRecruit/1.0)")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(Map.of("code", code))))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("WeChat phone number HTTP {} body={}", response.statusCode(), response.body());
                throw AuthException.upstream("手机号授权服务暂不可用");
            }
            JsonNode node = readJson(response.body());
            if (node == null) throw AuthException.upstream("手机号授权返回为空");
            int errcode = node.path("errcode").asInt(0);
            if (errcode != 0) {
                throw AuthException.badRequest("手机号授权失败：" + node.path("errmsg").asText("未知错误"));
            }
            String phone = node.path("phone_info").path("purePhoneNumber").asText(null);
            if (phone == null || phone.isBlank()) throw AuthException.upstream("手机号授权未返回号码");
            return phone;
        } catch (AuthException e) {
            throw e;
        } catch (Exception e) {
            log.warn("WeChat phone number request failed", e);
            throw AuthException.upstream("手机号授权服务暂不可用");
        }
    }

    private String accessToken() {
        long now = System.currentTimeMillis();
        if (accessToken != null && now < accessTokenExpiresAt) return accessToken;
        synchronized (this) {
            if (accessToken != null && System.currentTimeMillis() < accessTokenExpiresAt) return accessToken;
            try {
                String body = rest.get()
                        .uri(uri -> uri.path("/cgi-bin/token")
                                .queryParam("grant_type", "client_credential")
                                .queryParam("appid", appId)
                                .queryParam("secret", appSecret)
                                .build())
                        .header("User-Agent", "Mozilla/5.0 (compatible; GarmentRecruit/1.0)")
                        .retrieve()
                        .body(String.class);
                JsonNode node = readJson(body);
                if (node == null) throw AuthException.upstream("微信 access_token 返回为空");
                int errcode = node.path("errcode").asInt(0);
                if (errcode != 0) {
                    throw AuthException.upstream("微信 access_token 获取失败：" + node.path("errmsg").asText("未知错误"));
                }
                accessToken = node.path("access_token").asText(null);
                long expiresIn = node.path("expires_in").asLong(7200);
                if (accessToken == null || accessToken.isBlank()) throw AuthException.upstream("微信 access_token 为空");
                accessTokenExpiresAt = System.currentTimeMillis() + Math.max(60, expiresIn - 300) * 1000L;
                return accessToken;
            } catch (AuthException e) {
                throw e;
            } catch (Exception e) {
                log.warn("WeChat access_token request failed", e);
                throw AuthException.upstream("微信 access_token 服务暂不可用");
            }
        }
    }

    private JsonNode readJson(String body) {
        try {
            if (body == null || body.isBlank()) throw new IllegalStateException("empty body");
            return objectMapper.readTree(body);
        } catch (Exception e) {
            throw AuthException.upstream("微信返回格式异常");
        }
    }

    private static String devOpenId(String code) {
        String raw = code.startsWith("dev:") ? code.substring(4) : "dev-" + code;
        raw = raw.replaceAll("[^A-Za-z0-9_-]", "");
        if (raw.isBlank()) raw = "dev-user";
        return raw.length() > 120 ? raw.substring(0, 120) : raw;
    }

    public record Session(String openid, String sessionKey, String unionid) {}
}

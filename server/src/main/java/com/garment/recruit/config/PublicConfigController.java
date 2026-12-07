package com.garment.recruit.config;

import com.garment.recruit.common.ApiResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/config")
public class PublicConfigController {
    private final JdbcTemplate jdbc;
    public PublicConfigController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping("/public")
    public ApiResponse<PublicConfig> publicConfig() {
        String wechatId = config("serviceWechatId");
        String poster = config("serviceWechatPoster");
        return ApiResponse.ok(new PublicConfig(
                wechatId == null || wechatId.isBlank() ? "fuzhuangxinxi" : wechatId,
                "/assets/service-wechat-qr.jpg",
                poster == null || poster.isBlank() ? "/assets/service-wechat-poster.jpg" : poster));
    }

    private String config(String key) {
        try {
            return jdbc.queryForObject("SELECT config_value FROM system_configs WHERE config_key=?", String.class, key);
        } catch (Exception ignored) {
            return null;
        }
    }

    public record PublicConfig(String serviceWechatId, String serviceWechatQrPath, String serviceWechatPoster) {}
}

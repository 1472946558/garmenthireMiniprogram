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
        String wechatId = jdbc.queryForObject("SELECT config_value FROM system_configs WHERE config_key='serviceWechatId'", String.class);
        return ApiResponse.ok(new PublicConfig(wechatId == null ? "yangxianggen" : wechatId, "assets/service-wechat-qr.jpg"));
    }

    public record PublicConfig(String serviceWechatId, String serviceWechatQrPath) {}
}

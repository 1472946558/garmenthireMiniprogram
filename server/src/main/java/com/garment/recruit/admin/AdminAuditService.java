package com.garment.recruit.admin;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class AdminAuditService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public AdminAuditService(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public void log(long actorId, String action, String targetType, long targetId, Map<String, Object> detail) {
        try {
            String json = objectMapper.writeValueAsString(detail == null ? Map.of() : detail);
            jdbc.update("INSERT INTO audit_logs(actor_id,action,target_type,target_id,detail,created_at) VALUES (?,?,?,?,?,CURRENT_TIMESTAMP)",
                    actorId, action, targetType, targetId, json);
        } catch (Exception e) {
            throw new IllegalStateException("审计日志写入失败", e);
        }
    }
}

package com.garment.recruit.common;

import org.springframework.jdbc.support.KeyHolder;

import java.util.Map;

public final class DbKeys {
    private DbKeys() {}

    /**
     * H2/MySQL can return more than one generated column (for example ID and a
     * default CREATED_AT). KeyHolder#getKey() rejects that, so read the ID by name.
     */
    public static long requireId(KeyHolder keyHolder) {
        Map<String, Object> keys = keyHolder.getKeys();
        if (keys == null || keys.isEmpty()) throw new IllegalStateException("未返回数据库主键");
        for (Map.Entry<String, Object> entry : keys.entrySet()) {
            String name = entry.getKey();
            if (name != null && (name.equalsIgnoreCase("ID") || name.equalsIgnoreCase("GENERATED_KEY"))) {
                return ((Number) entry.getValue()).longValue();
            }
        }
        if (keys.size() == 1) {
            Object value = keys.values().iterator().next();
            if (value instanceof Number number) return number.longValue();
        }
        throw new IllegalStateException("无法识别数据库主键: " + keys.keySet());
    }
}

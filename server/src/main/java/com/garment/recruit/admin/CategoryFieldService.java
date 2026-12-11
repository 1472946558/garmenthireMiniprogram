package com.garment.recruit.admin;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class CategoryFieldService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public CategoryFieldService(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public List<FieldDef> publicFields(long categoryId) {
        return list(categoryId, true);
    }

    public List<FieldDef> adminFields(long categoryId) {
        return list(categoryId, false);
    }

    @Transactional
    public long create(FieldRequest request) {
        validate(request);
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM category_fields WHERE category_id=? AND field_key=?",
                Integer.class, request.categoryId(), request.fieldKey().trim());
        if (exists != null && exists > 0) throw new IllegalArgumentException("该分类下字段标识已存在");
        jdbc.update("""
                INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled,created_at)
                VALUES (?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP)
                """, request.categoryId(), request.fieldKey().trim(), request.label().trim(), request.fieldType().trim().toUpperCase(),
                Boolean.TRUE.equals(request.required()), request.placeholder(), optionsJson(request),
                request.sortOrder() == null ? 0 : request.sortOrder(), request.enabled() == null || request.enabled());
        return jdbc.queryForObject("SELECT MAX(id) FROM category_fields WHERE category_id=? AND field_key=?",
                Long.class, request.categoryId(), request.fieldKey().trim());
    }

    @Transactional
    public void update(long id, FieldRequest request) {
        validate(request);
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM category_fields WHERE category_id=? AND field_key=? AND id<>?",
                Integer.class, request.categoryId(), request.fieldKey().trim(), id);
        if (exists != null && exists > 0) throw new IllegalArgumentException("该分类下字段标识已存在");
        int changed = jdbc.update("""
                UPDATE category_fields SET category_id=?,field_key=?,label=?,field_type=?,required=?,placeholder=?,options_json=?,sort_order=?,enabled=?,updated_at=CURRENT_TIMESTAMP
                WHERE id=?
                """, request.categoryId(), request.fieldKey().trim(), request.label().trim(), request.fieldType().trim().toUpperCase(),
                Boolean.TRUE.equals(request.required()), request.placeholder(), optionsJson(request),
                request.sortOrder() == null ? 0 : request.sortOrder(), request.enabled() == null || request.enabled(), id);
        if (changed == 0) throw new IllegalArgumentException("字段不存在");
    }

    @Transactional
    public void delete(long id) {
        jdbc.update("DELETE FROM category_fields WHERE id=?", id);
    }

    public void validateValues(long categoryId, String extraData) {
        List<FieldDef> fields = publicFields(categoryId);
        if (fields.isEmpty()) return;
        JsonNode values;
        try { values = objectMapper.readTree(extraData == null || extraData.isBlank() ? "{}" : extraData); }
        catch (Exception e) { throw new IllegalArgumentException("业务字段格式不正确"); }
        for (FieldDef field : fields) {
            if (!field.required()) continue;
            String value = values.path(field.key()).asText("");
            if (value.isBlank()) throw new IllegalArgumentException("请填写" + field.label());
        }
    }

    private List<FieldDef> list(long categoryId, boolean onlyEnabled) {
        String sql = "SELECT id,category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled FROM category_fields WHERE category_id=?"
                + (onlyEnabled ? " AND enabled=TRUE" : "") + " ORDER BY sort_order,id";
        return jdbc.query(sql, (rs, rowNum) -> new FieldDef(
                rs.getLong("id"), rs.getLong("category_id"), rs.getString("field_key"), rs.getString("label"),
                rs.getString("field_type"), rs.getBoolean("required"), rs.getString("placeholder"),
                parseOptions(rs.getString("options_json")), rs.getInt("sort_order"), rs.getBoolean("enabled")), categoryId);
    }

    private List<String> parseOptions(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        try {
            JsonNode node = objectMapper.readTree(raw);
            List<String> options = new ArrayList<>();
            if (node.isArray()) node.forEach(item -> options.add(item.asText()));
            return options;
        } catch (Exception e) { return List.of(); }
    }

    private String optionsJson(FieldRequest request) {
        try {
            return objectMapper.writeValueAsString(request.options() == null ? List.of() : request.options());
        } catch (Exception e) { return "[]"; }
    }

    private void validate(FieldRequest request) {
        if (request == null || request.categoryId() <= 0) throw new IllegalArgumentException("请选择分类");
        String key = request.fieldKey() == null ? "" : request.fieldKey().trim();
        if (!key.matches("[A-Za-z][A-Za-z0-9_]{1,39}")) throw new IllegalArgumentException("字段标识必须是字母开头，2-40 位字母/数字/下划线");
        if (request.label() == null || request.label().isBlank()) throw new IllegalArgumentException("请填写字段名称");
        String type = request.fieldType() == null ? "TEXT" : request.fieldType().trim().toUpperCase();
        if (!List.of("TEXT", "TEXTAREA", "NUMBER", "SELECT").contains(type)) throw new IllegalArgumentException("字段类型不合法");
        if (type.equals("SELECT") && (request.options() == null || request.options().isEmpty())) throw new IllegalArgumentException("下拉字段必须填写选项");
    }

    public record FieldDef(long id, long categoryId, String key, String label, String fieldType, boolean required,
                           String placeholder, List<String> options, int sortOrder, boolean enabled) {}
    public record FieldRequest(long categoryId, String fieldKey, String label, String fieldType, Boolean required,
                               String placeholder, List<String> options, Integer sortOrder, Boolean enabled) {}
}

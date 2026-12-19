package com.garment.recruit.catalog;

import com.garment.recruit.common.ApiResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;
import java.sql.ResultSet;
import java.sql.SQLException;

@RestController
@RequestMapping("/api/v1")
public class CatalogController {
    private final JdbcTemplate jdbc;
    public CatalogController(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    @GetMapping("/categories")
    public ApiResponse<List<Category>> categories() {
        return ApiResponse.ok(jdbc.query("SELECT id,code,name,sort_order,enabled FROM categories WHERE enabled=TRUE ORDER BY sort_order,id", (rs, n) -> new Category(rs.getLong("id"), rs.getString("code"), rs.getString("name"), rs.getInt("sort_order"), rs.getBoolean("enabled"))));
    }
    @GetMapping("/sites")
    public ApiResponse<List<Site>> sites() {
        return ApiResponse.ok(jdbc.query("SELECT id,parent_id,level,name,official_name,site_code,administrative_code,geo_type,aliases,source_url,sort_order,enabled,is_featured FROM sites WHERE enabled=TRUE ORDER BY level,sort_order,id", this::site));
    }
    @GetMapping("/sites/{id}/children")
    public ApiResponse<List<Site>> siteChildren(@PathVariable Long id) {
        return ApiResponse.ok(jdbc.query("SELECT id,parent_id,level,name,official_name,site_code,administrative_code,geo_type,aliases,source_url,sort_order,enabled,is_featured FROM sites WHERE parent_id=? AND enabled=TRUE ORDER BY is_featured DESC,sort_order,id", this::site, id));
    }
    @GetMapping("/filter-dictionaries")
    public ApiResponse<List<FilterGroup>> filterDictionaries(@RequestParam String categoryCode) {
        String normalized = categoryCode == null ? "" : categoryCode.trim().toUpperCase();
        // 客户确认：出租/转让不再显示转让类型筛选，简历库不再显示职位筛选。
        if (List.of("RESUME", "RENT_TRANSFER").contains(normalized)) return ApiResponse.ok(List.of());
        List<FilterGroup> groups = jdbc.query(
                "SELECT g.id,g.code,g.name,g.sort_order FROM category_filter_groups g JOIN categories c ON c.id=g.category_id WHERE c.code=? AND g.enabled=TRUE AND c.enabled=TRUE ORDER BY g.sort_order,g.id",
                (rs, n) -> new FilterGroup(rs.getLong("id"), rs.getString("code"), rs.getString("name"), rs.getInt("sort_order"), jdbc.query(
                        "SELECT id,code,name,sort_order,enabled FROM category_filter_options WHERE group_id=? AND enabled=TRUE ORDER BY sort_order,id",
                        (optionRs, optionN) -> new FilterOption(optionRs.getLong("id"), optionRs.getString("code"), optionRs.getString("name"), optionRs.getInt("sort_order"), optionRs.getBoolean("enabled")), rs.getLong("id"))),
                normalized);
        return ApiResponse.ok(groups);
    }
    @GetMapping("/categories/{id}/filters")
    public ApiResponse<List<FilterGroup>> categoryFilters(@PathVariable Long id) {
        String code = jdbc.queryForObject("SELECT code FROM categories WHERE id=? AND enabled=TRUE", String.class, id);
        return filterDictionaries(code);
    }
    private Site site(ResultSet rs, int ignored) throws SQLException {
        return new Site(rs.getLong("id"), rs.getObject("parent_id", Long.class), rs.getInt("level"), rs.getString("name"), rs.getString("official_name"), rs.getString("site_code"), rs.getString("administrative_code"), rs.getString("geo_type"), rs.getString("aliases"), rs.getString("source_url"), rs.getInt("sort_order"), rs.getBoolean("enabled"), rs.getBoolean("is_featured"));
    }
    public record Category(Long id, String code, String name, Integer sortOrder, Boolean enabled) {}
    public record Site(Long id, Long parentId, Integer level, String name, String officialName, String siteCode, String administrativeCode, String geoType, String aliases, String sourceUrl, Integer sortOrder, Boolean enabled, Boolean featured) {}
    public record FilterGroup(Long id, String code, String name, Integer sortOrder, List<FilterOption> options) {}
    public record FilterOption(Long id, String code, String name, Integer sortOrder, Boolean enabled) {}
}

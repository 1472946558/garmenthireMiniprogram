package com.garment.recruit.catalog;

import com.garment.recruit.common.ApiResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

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
        return ApiResponse.ok(jdbc.query("SELECT id,parent_id,level,name,sort_order,enabled FROM sites WHERE enabled=TRUE ORDER BY level,sort_order,id", (rs, n) -> new Site(rs.getLong("id"), rs.getObject("parent_id", Long.class), rs.getInt("level"), rs.getString("name"), rs.getInt("sort_order"), rs.getBoolean("enabled"))));
    }
    @GetMapping("/filter-dictionaries")
    public ApiResponse<List<FilterGroup>> filterDictionaries(@RequestParam String categoryCode) {
        String normalized = categoryCode == null ? "" : categoryCode.trim().toUpperCase();
        String groupCategory = "RESUME".equals(normalized) ? "RECRUIT" : normalized;
        List<FilterGroup> groups = jdbc.query(
                "SELECT g.id,g.code,g.name,g.sort_order FROM category_filter_groups g JOIN categories c ON c.id=g.category_id WHERE c.code=? AND g.enabled=TRUE AND c.enabled=TRUE ORDER BY g.sort_order,g.id",
                (rs, n) -> new FilterGroup(rs.getLong("id"), rs.getString("code"), rs.getString("name"), rs.getInt("sort_order"), jdbc.query(
                        "SELECT id,code,name,sort_order,enabled FROM category_filter_options WHERE group_id=? AND enabled=TRUE ORDER BY sort_order,id",
                        (optionRs, optionN) -> new FilterOption(optionRs.getLong("id"), optionRs.getString("code"), optionRs.getString("name"), optionRs.getInt("sort_order"), optionRs.getBoolean("enabled")), rs.getLong("id"))),
                groupCategory);
        return ApiResponse.ok(groups);
    }
    public record Category(Long id, String code, String name, Integer sortOrder, Boolean enabled) {}
    public record Site(Long id, Long parentId, Integer level, String name, Integer sortOrder, Boolean enabled) {}
    public record FilterGroup(Long id, String code, String name, Integer sortOrder, List<FilterOption> options) {}
    public record FilterOption(Long id, String code, String name, Integer sortOrder, Boolean enabled) {}
}

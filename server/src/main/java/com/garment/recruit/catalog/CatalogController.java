package com.garment.recruit.catalog;

import com.garment.recruit.common.ApiResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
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
    public record Category(Long id, String code, String name, Integer sortOrder, Boolean enabled) {}
    public record Site(Long id, Long parentId, Integer level, String name, Integer sortOrder, Boolean enabled) {}
}

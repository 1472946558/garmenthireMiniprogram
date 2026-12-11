package com.garment.recruit.admin;

import com.garment.recruit.auth.AuthContext;
import com.garment.recruit.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class CategoryFieldController {
    private final CategoryFieldService service;

    public CategoryFieldController(CategoryFieldService service) {
        this.service = service;
    }

    @GetMapping("/categories/{categoryId}/fields")
    public ApiResponse<List<CategoryFieldService.FieldDef>> publicFields(@PathVariable long categoryId) {
        return ApiResponse.ok(service.publicFields(categoryId));
    }

    @GetMapping("/admin/category-fields")
    public ApiResponse<List<CategoryFieldService.FieldDef>> adminFields(@RequestParam long categoryId) {
        AuthContext.requireAdmin();
        return ApiResponse.ok(service.adminFields(categoryId));
    }

    @PostMapping("/admin/category-fields")
    public ApiResponse<Long> create(@RequestBody CategoryFieldService.FieldRequest request) {
        AuthContext.requireAdmin();
        return ApiResponse.ok(service.create(request));
    }

    @PutMapping("/admin/category-fields/{id}")
    public ApiResponse<Void> update(@PathVariable long id, @RequestBody CategoryFieldService.FieldRequest request) {
        AuthContext.requireAdmin();
        service.update(id, request);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/admin/category-fields/{id}")
    public ApiResponse<Void> delete(@PathVariable long id) {
        AuthContext.requireAdmin();
        service.delete(id);
        return ApiResponse.ok(null);
    }
}

package com.garment.recruit.admin;

import com.garment.recruit.auth.AuthContext;
import com.garment.recruit.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/posts")
public class AdminPostController {
    private final AdminPostService service;

    public AdminPostController(AdminPostService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<List<AdminPostService.AdminPostView>> list() {
        AuthContext.requireAdmin();
        return ApiResponse.ok(service.list());
    }

    @GetMapping("/{id}")
    public ApiResponse<AdminPostService.AdminPostView> detail(@PathVariable long id) {
        AuthContext.requireAdmin();
        AdminPostService.AdminPostView view = service.detail(id);
        if (view == null) throw new IllegalArgumentException("信息不存在或已删除");
        return ApiResponse.ok(view);
    }

    @PostMapping
    public ApiResponse<Long> create(@RequestBody AdminPostService.AdminPostRequest request) {
        long adminId = AuthContext.requireAdminId();
        return ApiResponse.ok(service.create(request, adminId));
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> update(@PathVariable long id, @RequestBody AdminPostService.AdminPostRequest request) {
        long adminId = AuthContext.requireAdminId();
        service.update(id, request, adminId);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable long id) {
        long adminId = AuthContext.requireAdminId();
        service.delete(id, adminId);
        return ApiResponse.ok(null);
    }
}

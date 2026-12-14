package com.garment.recruit.admin;

import com.garment.recruit.auth.AuthContext;
import com.garment.recruit.common.ApiResponse;
import com.garment.recruit.pin.PinService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/posts")
public class AdminPostController {
    private final AdminPostService service;
    private final PinService pinService;
    private final AdminReviewService reviewService;

    public AdminPostController(AdminPostService service, PinService pinService, AdminReviewService reviewService) {
        this.service = service;
        this.pinService = pinService;
        this.reviewService = reviewService;
    }

    @GetMapping
    public ApiResponse<List<AdminPostService.AdminPostView>> list() {
        AuthContext.requireAdmin();
        return ApiResponse.ok(service.list());
    }


    @PostMapping("/approve-machine-passed")
    public ApiResponse<AdminReviewService.BulkResult> approveMachinePassed() {
        return ApiResponse.ok(reviewService.approveMachinePassed(AuthContext.requireAdminId()));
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

    @PostMapping("/{id}/pin")
    public ApiResponse<Long> pin(@PathVariable long id, @RequestBody(required = false) PinRequest request) {
        long adminId = AuthContext.requireAdminId();
        return ApiResponse.ok(pinService.freePin(id, request == null ? 30 : request.days(), adminId));
    }

    @DeleteMapping("/{id}/pin")
    public ApiResponse<Void> cancelPin(@PathVariable long id) {
        long adminId = AuthContext.requireAdminId();
        pinService.cancelFree(id, adminId, "管理员取消置顶");
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/refresh")
    public ApiResponse<Void> refresh(@PathVariable long id) {
        long adminId = AuthContext.requireAdminId();
        pinService.refreshPost(id, adminId);
        return ApiResponse.ok(null);
    }

    public record PinRequest(int days) {}
}

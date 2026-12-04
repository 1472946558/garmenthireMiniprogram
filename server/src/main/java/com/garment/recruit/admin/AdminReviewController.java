package com.garment.recruit.admin;

import com.garment.recruit.auth.AuthContext;
import com.garment.recruit.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/reviews")
public class AdminReviewController {
    private final AdminReviewService service;

    public AdminReviewController(AdminReviewService service) {
        this.service = service;
    }

    @GetMapping("/pending")
    public ApiResponse<AdminReviewService.Page> pending(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        AuthContext.requireAdmin();
        return ApiResponse.ok(service.pending(page, pageSize));
    }

    @GetMapping("/{postId}")
    public ApiResponse<AdminReviewService.Detail> detail(@PathVariable long postId) {
        AuthContext.requireAdmin();
        AdminReviewService.Detail detail = service.detail(postId);
        if (detail == null) throw new IllegalArgumentException("信息不存在");
        return ApiResponse.ok(detail);
    }

    @GetMapping("/reasons")
    public ApiResponse<java.util.List<ReviewReasons.Reason>> reasons() {
        AuthContext.requireAdmin();
        return ApiResponse.ok(ReviewReasons.ALL);
    }

    @PostMapping("/{postId}/approve")
    public ApiResponse<Void> approve(@PathVariable long postId, @RequestBody(required = false) ReviewNote request) {
        long adminId = AuthContext.requireAdminId();
        service.approve(postId, adminId, request == null ? null : request.note());
        return ApiResponse.ok(null);
    }

    @PostMapping("/{postId}/reject")
    public ApiResponse<Void> reject(@PathVariable long postId, @RequestBody RejectRequest request) {
        long adminId = AuthContext.requireAdminId();
        service.reject(postId, adminId, request.reasonCode(), request.note());
        return ApiResponse.ok(null);
    }

    public record ReviewNote(String note) {}
    public record RejectRequest(String reasonCode, String note) {}
}

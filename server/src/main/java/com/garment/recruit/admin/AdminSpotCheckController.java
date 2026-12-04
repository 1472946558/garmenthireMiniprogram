package com.garment.recruit.admin;

import com.garment.recruit.auth.AuthContext;
import com.garment.recruit.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/spot-checks")
public class AdminSpotCheckController {
    private final AdminSpotCheckService service;

    public AdminSpotCheckController(AdminSpotCheckService service) {
        this.service = service;
    }

    @GetMapping("/candidates")
    public ApiResponse<List<AdminSpotCheckService.SpotCandidate>> candidates(@RequestParam(defaultValue = "10") int limit) {
        AuthContext.requireAdmin();
        return ApiResponse.ok(service.candidates(limit));
    }

    @PostMapping
    public ApiResponse<Void> mark(@RequestBody MarkRequest request) {
        long adminId = AuthContext.requireAdminId();
        service.mark(request.postId(), adminId, request.result(), request.note());
        return ApiResponse.ok(null);
    }

    @GetMapping("/history")
    public ApiResponse<List<AdminSpotCheckService.SpotHistory>> history(@RequestParam(defaultValue = "20") int limit) {
        AuthContext.requireAdmin();
        return ApiResponse.ok(service.history(limit));
    }

    public record MarkRequest(long postId, String result, String note) {}
}

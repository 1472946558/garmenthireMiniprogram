package com.garment.recruit.admin;

import com.garment.recruit.auth.AuthContext;
import com.garment.recruit.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/certifications")
public class AdminCertificationController {
    private final CertificationService service;

    public AdminCertificationController(CertificationService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<List<CertificationService.AdminCertification>> list(@RequestParam(required = false) String status) {
        AuthContext.requireAdmin();
        return ApiResponse.ok(service.adminList(status));
    }

    @PostMapping("/{id}/review")
    public ApiResponse<Void> review(@PathVariable long id, @RequestBody ReviewRequest request) {
        long adminId = AuthContext.requireAdminId();
        service.review(id, adminId, Boolean.TRUE.equals(request.approved()), request.note());
        return ApiResponse.ok(null);
    }

    public record ReviewRequest(Boolean approved, String note) {}
}

package com.garment.recruit.admin;

import com.garment.recruit.auth.AuthContext;
import com.garment.recruit.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/appeals")
public class AdminAppealController {
    private final AdminAppealService service;

    public AdminAppealController(AdminAppealService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<List<AdminAppealService.AppealView>> list(@RequestParam(required = false) String status) {
        AuthContext.requireAdmin();
        return ApiResponse.ok(service.list(status));
    }

    @PostMapping("/{id}/resolve")
    public ApiResponse<Void> resolve(@PathVariable long id, @RequestBody ResolveRequest request) {
        long adminId = AuthContext.requireAdminId();
        service.resolve(id, adminId, Boolean.TRUE.equals(request.approved()), request.note());
        return ApiResponse.ok(null);
    }

    public record ResolveRequest(Boolean approved, String note) {}
}

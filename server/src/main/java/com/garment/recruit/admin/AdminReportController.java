package com.garment.recruit.admin;

import com.garment.recruit.auth.AuthContext;
import com.garment.recruit.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/reports")
public class AdminReportController {
    private final AdminReportService service;

    public AdminReportController(AdminReportService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<List<AdminReportService.ReportView>> list(@RequestParam(required = false) String status) {
        AuthContext.requireAdmin();
        return ApiResponse.ok(service.list(status));
    }

    @PostMapping("/{id}/resolve")
    public ApiResponse<Void> resolve(@PathVariable long id, @RequestBody ResolveRequest request) {
        long adminId = AuthContext.requireAdminId();
        service.resolve(id, adminId, request.action(), request.note());
        return ApiResponse.ok(null);
    }

    public record ResolveRequest(String action, String note) {}
}

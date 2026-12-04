package com.garment.recruit.admin;

import com.garment.recruit.auth.AuthContext;
import com.garment.recruit.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/auth")
public class AdminAuthController {
    private final AdminAuthService service;

    public AdminAuthController(AdminAuthService service) {
        this.service = service;
    }

    @PostMapping("/login")
    public ApiResponse<AdminAuthService.LoginResult> login(@RequestBody LoginRequest request) {
        return ApiResponse.ok(service.login(request == null ? null : request.username(), request == null ? null : request.password()));
    }

    @GetMapping("/me")
    public ApiResponse<AdminAuthService.AdminUser> me() {
        return ApiResponse.ok(service.me(AuthContext.requireAdminId()));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout() {
        return ApiResponse.ok(null);
    }

    public record LoginRequest(String username, String password) {}
}

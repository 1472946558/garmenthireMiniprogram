package com.garment.recruit.auth;

import com.garment.recruit.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/auth/login")
    public ApiResponse<AuthService.LoginResult> login(@RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request == null ? null : request.code()));
    }

    @PostMapping("/auth/phone")
    public ApiResponse<AuthService.User> bindPhone(@RequestBody(required = false) PhoneRequest request) {
        long userId = AuthContext.requireUserId();
        return ApiResponse.ok(authService.bindPhone(userId, request == null ? null : request.code(), request == null ? null : request.phone()));
    }

    @GetMapping("/me")
    public ApiResponse<AuthService.User> me() {
        return ApiResponse.ok(authService.me(AuthContext.requireUserId()));
    }

    @PostMapping("/auth/logout")
    public ApiResponse<Void> logout() {
        return ApiResponse.ok(null);
    }

    public record LoginRequest(String code) {}
    public record PhoneRequest(String code, String phone) {}
}

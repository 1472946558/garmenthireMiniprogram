package com.garment.recruit.auth;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class AuthContext {
    private AuthContext() {}

    public static JwtService.Principal principalOrNull() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof JwtService.Principal principal) {
            return principal;
        }
        return null;
    }

    public static Long userIdOrNull() {
        JwtService.Principal principal = principalOrNull();
        return principal == null || !principal.isUser() ? null : principal.userId();
    }

    public static long requireUserId() {
        Long userId = userIdOrNull();
        if (userId == null) throw AuthException.unauthorized("请先登录");
        return userId;
    }

    public static JwtService.Principal requireAdmin() {
        JwtService.Principal principal = principalOrNull();
        if (principal == null || !principal.isAdmin()) throw AuthException.unauthorized("请先登录管理后台");
        return principal;
    }

    public static long requireAdminId() {
        return requireAdmin().userId();
    }
}

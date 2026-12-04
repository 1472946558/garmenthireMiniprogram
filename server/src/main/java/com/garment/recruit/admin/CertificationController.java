package com.garment.recruit.admin;

import com.garment.recruit.auth.AuthContext;
import com.garment.recruit.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class CertificationController {
    private final CertificationService service;

    public CertificationController(CertificationService service) {
        this.service = service;
    }

    @PostMapping("/certifications")
    public ApiResponse<Void> submit(@RequestBody CertificationService.SubmitRequest request) {
        service.submit(AuthContext.requireUserId(), request);
        return ApiResponse.ok(null);
    }

    @GetMapping("/me/certifications")
    public ApiResponse<List<CertificationService.MyCertification>> mine() {
        return ApiResponse.ok(service.mine(AuthContext.requireUserId()));
    }
}

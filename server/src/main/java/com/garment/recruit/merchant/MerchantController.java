package com.garment.recruit.merchant;

import com.garment.recruit.auth.AuthContext;
import com.garment.recruit.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/merchant")
public class MerchantController {
    private final MerchantService service;

    public MerchantController(MerchantService service) { this.service = service; }

    @GetMapping("/me")
    public ApiResponse<MerchantService.MerchantIdentity> me() {
        return ApiResponse.ok(service.requireMerchant(AuthContext.requireUserId()));
    }

    @GetMapping("/posts")
    public ApiResponse<List<MerchantService.MerchantPost>> posts(@RequestParam(required = false) String status,
                                                                 @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(service.posts(AuthContext.requireUserId(), status, keyword));
    }


    @PostMapping("/posts/approve-machine-passed")
    public ApiResponse<MerchantService.BulkResult> approveMachinePassed() {
        return ApiResponse.ok(service.approveMachinePassed(AuthContext.requireUserId()));
    }

    @PostMapping("/posts/{id}/approve")
    public ApiResponse<Void> approve(@PathVariable long id, @RequestBody(required = false) NoteRequest request) {
        service.approve(id, AuthContext.requireUserId(), request == null ? null : request.note());
        return ApiResponse.ok(null);
    }

    @PostMapping("/posts/{id}/reject")
    public ApiResponse<Void> reject(@PathVariable long id, @RequestBody ReasonRequest request) {
        service.reject(id, AuthContext.requireUserId(), request == null ? null : request.reason());
        return ApiResponse.ok(null);
    }

    @PostMapping("/posts/{id}/offline")
    public ApiResponse<Void> offline(@PathVariable long id, @RequestBody(required = false) ReasonRequest request) {
        service.offline(id, AuthContext.requireUserId(), request == null ? null : request.reason());
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/posts/{id}")
    public ApiResponse<Void> delete(@PathVariable long id) {
        service.delete(id, AuthContext.requireUserId());
        return ApiResponse.ok(null);
    }

    @PostMapping("/posts/{id}/pin")
    public ApiResponse<Long> pin(@PathVariable long id, @RequestBody(required = false) PinRequest request) {
        service.pin(id, AuthContext.requireUserId(), request == null ? 30 : request.days());
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/posts/{id}/pin")
    public ApiResponse<Void> cancelPin(@PathVariable long id) {
        service.cancelPin(id, AuthContext.requireUserId());
        return ApiResponse.ok(null);
    }

    @PostMapping("/posts/{id}/refresh")
    public ApiResponse<Void> refresh(@PathVariable long id) {
        service.refresh(id, AuthContext.requireUserId());
        return ApiResponse.ok(null);
    }

    public record PinRequest(int days) {}

    public record NoteRequest(String note) {}
    public record ReasonRequest(String reason) {}
}

package com.garment.recruit.pin;

import com.garment.recruit.auth.AuthContext;
import com.garment.recruit.common.ApiResponse;

import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class PinController {
    private final PinService service;
    public PinController(PinService service) { this.service = service; }

    @GetMapping("/pin/config")
    public ApiResponse<PinService.PinConfig> config() { return ApiResponse.ok(service.config()); }

    @GetMapping("/posts/{postId}/pin")
    public ApiResponse<PinService.PinStatus> status(@PathVariable long postId) {
        return ApiResponse.ok(service.pinStatus(postId, AuthContext.requireUserId()));
    }

    @GetMapping("/orders/pin")
    public ApiResponse<List<PinService.OrderView>> orders() {
        return ApiResponse.ok(service.orders(AuthContext.requireUserId()));
    }

    @PostMapping("/orders/pin")
    public ApiResponse<PinService.OrderResult> create(@RequestBody PinService.CreateOrder request) { return ApiResponse.ok(service.createOrder(request, AuthContext.requireUserId())); }

    @PostMapping("/payment/notify")
    public ApiResponse<PinService.OrderResult> notify(@RequestBody PinService.PaymentNotify request) { return ApiResponse.ok(service.notifyPayment(request)); }

    @PostMapping("/admin/pins/free")
    public ApiResponse<Long> free(@RequestBody FreePinRequest request) { long adminId = AuthContext.requireAdminId(); return ApiResponse.ok(service.freePin(request.postId(), request.days(), adminId)); }

    @PostMapping("/admin/pins/{id}/revoke")
    public ApiResponse<Void> revoke(@PathVariable long id, @RequestBody(required = false) Reason request) { AuthContext.requireAdmin(); service.revoke(id, request == null ? "管理员撤销" : request.reason()); return ApiResponse.ok(null); }

    @PostMapping("/admin/pins/refresh")
    public ApiResponse<Integer> refreshNow() { AuthContext.requireAdmin(); return ApiResponse.ok(service.refreshDue()); }

    public record FreePinRequest(long postId, int days, Long adminId) {}
    public record Reason(String reason) {}
}

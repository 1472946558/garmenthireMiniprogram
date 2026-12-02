package com.garment.recruit.pin;

import com.garment.recruit.common.ApiResponse;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class PinController {
    private final PinService service;
    public PinController(PinService service) { this.service = service; }

    @GetMapping("/pin/config")
    public ApiResponse<PinService.PinConfig> config() { return ApiResponse.ok(service.config()); }

    @PostMapping("/orders/pin")
    public ApiResponse<PinService.OrderResult> create(@RequestBody PinService.CreateOrder request) { return ApiResponse.ok(service.createOrder(request)); }

    @PostMapping("/payment/notify")
    public ApiResponse<PinService.OrderResult> notify(@RequestBody PinService.PaymentNotify request) { return ApiResponse.ok(service.notifyPayment(request)); }

    @PostMapping("/admin/pins/free")
    public ApiResponse<Long> free(@RequestBody FreePinRequest request) { return ApiResponse.ok(service.freePin(request.postId(), request.days(), request.adminId() == null ? 1 : request.adminId())); }

    @PostMapping("/admin/pins/{id}/revoke")
    public ApiResponse<Void> revoke(@PathVariable long id, @RequestBody(required = false) Reason request) { service.revoke(id, request == null ? "管理员撤销" : request.reason()); return ApiResponse.ok(null); }

    @PostMapping("/admin/pins/refresh")
    public ApiResponse<Integer> refreshNow() { return ApiResponse.ok(service.refreshDue()); }

    public record FreePinRequest(long postId, int days, Long adminId) {}
    public record Reason(String reason) {}
}

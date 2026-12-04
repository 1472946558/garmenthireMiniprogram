package com.garment.recruit.wallet;

import com.garment.recruit.auth.AuthContext;
import com.garment.recruit.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/wallet")
public class WalletController {
    private final WalletService service;

    public WalletController(WalletService service) { this.service = service; }

    @GetMapping("/packages")
    public ApiResponse<?> packages() { return ApiResponse.ok(service.packages()); }

    @GetMapping
    public ApiResponse<?> balance() { return ApiResponse.ok(service.balance(AuthContext.requireUserId())); }

    @GetMapping("/orders")
    public ApiResponse<?> orders() { return ApiResponse.ok(service.orders(AuthContext.requireUserId())); }

    @PostMapping("/recharge-orders")
    public ApiResponse<?> create(@RequestBody WalletService.CreateRechargeOrder request) { return ApiResponse.ok(service.createOrder(request, AuthContext.requireUserId())); }

    @PostMapping("/payment-notify")
    public ApiResponse<?> notify(@RequestBody WalletService.PaymentNotify request) { return ApiResponse.ok(service.notifyPayment(request)); }
}

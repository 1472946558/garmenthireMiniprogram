package com.garment.recruit.wallet;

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
    public ApiResponse<?> balance(@RequestParam(defaultValue = "1") long userId) { return ApiResponse.ok(service.balance(userId)); }

    @GetMapping("/orders")
    public ApiResponse<?> orders(@RequestParam(defaultValue = "1") long userId) { return ApiResponse.ok(service.orders(userId)); }

    @PostMapping("/recharge-orders")
    public ApiResponse<?> create(@RequestBody WalletService.CreateRechargeOrder request) { return ApiResponse.ok(service.createOrder(request)); }

    @PostMapping("/payment-notify")
    public ApiResponse<?> notify(@RequestBody WalletService.PaymentNotify request) { return ApiResponse.ok(service.notifyPayment(request)); }
}

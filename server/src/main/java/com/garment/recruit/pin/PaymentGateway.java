package com.garment.recruit.pin;

public interface PaymentGateway {
    PaymentResult createOrder(String orderNo, long amountFen);
    record PaymentResult(String mode, String prepayToken) {}
}

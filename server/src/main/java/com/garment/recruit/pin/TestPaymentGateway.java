package com.garment.recruit.pin;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile({"dev", "docker-dev"})
public class TestPaymentGateway implements PaymentGateway {
    @Override public PaymentResult createOrder(String orderNo, long amountFen) { return new PaymentResult("TEST", "test-prepay-" + orderNo); }
}

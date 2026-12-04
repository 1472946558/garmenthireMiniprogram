package com.garment.recruit.pin;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!dev & !docker-dev")
public class WechatPaymentGateway implements PaymentGateway {
    @Override public PaymentResult createOrder(String orderNo, long amountFen) {
        if (System.getenv("WECHAT_MCH_ID") == null || System.getenv("WECHAT_API_V3_KEY") == null) {
            throw new IllegalStateException("缺少微信支付商户号或 API v3 密钥，禁止在生产环境模拟支付");
        }
        return new PaymentResult("WECHAT", "WECHAT_PREPAY_REQUIRED");
    }
}

package com.garment.recruit;

import com.garment.recruit.auth.JwtService;
import com.garment.recruit.security.ProductionSecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ProductionSecurityTest.StubController.class)
@Import(ProductionSecurityConfig.class)
@ActiveProfiles("prod")
class ProductionSecurityTest {
    @Autowired MockMvc mvc;
    @MockBean JwtService jwtService;

    @Test
    void unauthenticatedAdminAndPaymentRequestsAreDenied() throws Exception {
        mvc.perform(post("/api/v1/admin/posts/1/review")).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/payment/notify")).andExpect(status().isForbidden());
    }

    @RestController
    static class StubController {
        @PostMapping("/api/v1/admin/posts/1/review")
        void review() {}

        @PostMapping("/api/v1/payment/notify")
        void paymentNotify() {}
    }
}

package com.garment.recruit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class AuthFlowTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper objectMapper;

    @Test
    void loginCreatesUserAndReturnsJwt() throws Exception {
        jdbc.update("UPDATE users SET phone=NULL WHERE openid='auth-flow-user'");
        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"dev:auth-flow-user\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.needPhone").value(true))
                .andExpect(jsonPath("$.data.user.openid").value("auth-flow-user"))
                .andReturn();
        String token = token(result);
        assertFalse(token.isBlank());
        assertTrue(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE openid='auth-flow-user'", Integer.class) > 0);
    }

    @Test
    void meRequiresToken() throws Exception {
        mvc.perform(get("/api/v1/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + login()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.openid").value("auth-flow-user"));
    }

    @Test
    void postCreationUsesAuthenticatedUserAndIgnoresClientUserId() throws Exception {
        String token = login();
        long authUserId = jdbc.queryForObject("SELECT id FROM users WHERE openid='auth-flow-user'", Long.class);
        String title = "AUTH-TEST-" + System.nanoTime();
        MvcResult result = mvc.perform(post("/api/v1/posts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":999,"siteId":2,"categoryId":1,"title":"%s","content":"auth flow test","contactName":"测试","contactPhone":"13800138000","addressText":"测试地址","extraData":"{}"}
                                """.formatted(title)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn();
        long postId = Long.parseLong(json(result).path("data").path("postId").asText());
        Long ownerId = jdbc.queryForObject("SELECT user_id FROM posts WHERE id=?", Long.class, postId);
        assertEquals(authUserId, ownerId);
        assertNotEquals(999L, ownerId);
    }

    @Test
    void publishRequiresToken() throws Exception {
        mvc.perform(post("/api/v1/posts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"siteId\":2,\"categoryId\":1,\"title\":\"no auth\",\"content\":\"x\",\"contactName\":\"x\",\"contactPhone\":\"13800138000\",\"extraData\":\"{}\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void publicPhoneIsMaskedAndLoggedInPhoneIsFull() throws Exception {
        mvc.perform(get("/api/v1/posts/2001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.contactPhone").value("139****2001"));
        mvc.perform(get("/api/v1/posts/2001").header("Authorization", "Bearer " + login()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.contactPhone").value("13900002001"));
    }

    @Test
    void devPhoneBindingUpdatesCurrentUser() throws Exception {
        String token = login();
        mvc.perform(post("/api/v1/auth/phone")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"13800138000\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.phone").value("13800138000"));
        assertEquals("13800138000", jdbc.queryForObject("SELECT phone FROM users WHERE openid='auth-flow-user'", String.class));
    }

    @Test
    void favoritesRequireToken() throws Exception {
        mvc.perform(post("/api/v1/favorites")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"postId\":2001}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/favorites")
                        .header("Authorization", "Bearer " + login())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"postId\":2001}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.favorited").value(true));
    }

    @Test
    void walletRequiresTokenAndUsesAuthenticatedUser() throws Exception {
        mvc.perform(get("/api/v1/wallet")).andExpect(status().isUnauthorized());
        String token = login();
        mvc.perform(get("/api/v1/wallet").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").isNotEmpty());
        mvc.perform(post("/api/v1/wallet/recharge-orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"coins\":20,\"idempotencyKey\":\"auth-test-%d\",\"paymentMode\":\"TEST_SUCCESS\"}".formatted(System.nanoTime())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("当前为免费发布期，暂未开放在线支付"));
    }

    private String login() throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"dev:auth-flow-user\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return token(result);
    }

    private String token(MvcResult result) throws Exception {
        return json(result).path("data").path("token").asText();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}

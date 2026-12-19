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

import java.sql.Timestamp;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = "app.monetization-enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class PinFlowTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper objectMapper;

    @Test
    void pinConfigHasSliderLimits() throws Exception {
        mvc.perform(get("/api/v1/pin/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.priceFen").value(1000))
                .andExpect(jsonPath("$.data.maxDays").value(30))
                .andExpect(jsonPath("$.data.maxTotalDays").value(60))
                .andExpect(jsonPath("$.data.shareTip").isNotEmpty());
    }

    @Test
    void purchasePinSetsLatestTimeAndCreatesOrder() throws Exception {
        String userToken = userLogin("dev:pin-flow-user");
        long postId = createPublishedPost(userToken, "PIN-TIME-" + System.nanoTime());
        Timestamp oldTime = Timestamp.from(Instant.now().minusSeconds(3600));
        jdbc.update("UPDATE posts SET published_at=? WHERE id=?", oldTime, postId);
        MvcResult orderResult = mvc.perform(post("/api/v1/orders/pin")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"postId":%d,"days":3,"idempotencyKey":"pin-%d","paymentMode":"TEST_SUCCESS"}
                                """.formatted(postId, System.nanoTime())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"))
                .andExpect(jsonPath("$.data.amountFen").value(3000))
                .andReturn();
        long orderId = Long.parseLong(json(orderResult).path("data").path("orderId").asText());
        assertEquals("PAID", jdbc.queryForObject("SELECT status FROM payment_orders WHERE id=?", String.class, orderId));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM pin_entitlements WHERE order_id=? AND status='ACTIVE'", Integer.class, orderId));
        Timestamp newTime = jdbc.queryForObject("SELECT published_at FROM posts WHERE id=?", Timestamp.class, postId);
        assertTrue(newTime.after(oldTime));
        assertNull(jdbc.queryForObject("SELECT expire_at FROM posts WHERE id=?", Timestamp.class, postId));

        mvc.perform(get("/api/v1/posts/" + postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isPinned").value(true));
        mvc.perform(get("/api/v1/posts/" + postId + "/pin").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pinned").value(true))
                .andExpect(jsonPath("$.data.remainingDays").isNumber());
        mvc.perform(get("/api/v1/orders/pin").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].orderId").value(orderId))
                .andExpect(jsonPath("$.data[0].title").isNotEmpty());
    }

    @Test
    void daysAndTotalDurationAreLimited() throws Exception {
        String userToken = userLogin("dev:pin-limit-user");
        long postId = createPublishedPost(userToken, "PIN-LIMIT-" + System.nanoTime());
        mvc.perform(post("/api/v1/orders/pin")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"postId\":%d,\"days\":31,\"idempotencyKey\":\"limit-%d\",\"paymentMode\":\"TEST_SUCCESS\"}".formatted(postId, System.nanoTime())))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/orders/pin")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"postId\":%d,\"days\":0,\"idempotencyKey\":\"limit-%d\",\"paymentMode\":\"TEST_SUCCESS\"}".formatted(postId, System.nanoTime())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cannotPinAnotherUsersPost() throws Exception {
        String owner = userLogin("dev:pin-owner");
        String other = userLogin("dev:pin-other");
        long postId = createPublishedPost(owner, "PIN-OWNER-" + System.nanoTime());
        mvc.perform(post("/api/v1/orders/pin")
                        .header("Authorization", "Bearer " + other)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"postId\":%d,\"days\":1,\"idempotencyKey\":\"other-%d\",\"paymentMode\":\"TEST_SUCCESS\"}".formatted(postId, System.nanoTime())))
                .andExpect(status().isBadRequest());
    }

    private long createPublishedPost(String token, String title) throws Exception {
        MvcResult created = mvc.perform(post("/api/v1/posts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteId":2,"categoryId":1,"title":"%s","content":"正常置顶测试内容","contactName":"置顶测试","contactPhone":"13800138000","addressText":"测试地址","extraData":"{}"}
                                """.formatted(title)))
                .andExpect(status().isOk())
                .andReturn();
        long postId = Long.parseLong(json(created).path("data").path("postId").asText());
        String adminToken = adminLogin();
        mvc.perform(post("/api/v1/admin/reviews/" + postId + "/approve")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
        return postId;
    }

    private String adminLogin() throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return json(result).path("data").path("token").asText();
    }

    private String userLogin(String code) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"%s\"}".formatted(code)))
                .andExpect(status().isOk())
                .andReturn();
        return json(result).path("data").path("token").asText();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}

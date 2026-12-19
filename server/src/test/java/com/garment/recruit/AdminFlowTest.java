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
class AdminFlowTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper objectMapper;

    @Test
    void adminAccountsBootstrappedAndLoginWorks() throws Exception {
        String bossToken = adminLogin("admin", "admin123");
        String opsToken = adminLogin("ops", "ops123");
        mvc.perform(get("/api/v1/admin/auth/me").header("Authorization", "Bearer " + bossToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("ADMIN"));
        mvc.perform(get("/api/v1/admin/auth/me").header("Authorization", "Bearer " + opsToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("OPS"));
        mvc.perform(post("/api/v1/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void pendingReviewCanBeApproved() throws Exception {
        String userToken = userLogin();
        long postId = createPost(userToken, "ADMIN-APPROVE-" + System.nanoTime());
        String adminToken = adminLogin("admin", "admin123");
        mvc.perform(get("/api/v1/admin/reviews/pending").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").isNumber());
        mvc.perform(get("/api/v1/admin/reviews/" + postId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.item.id").value(postId));
        mvc.perform(post("/api/v1/admin/reviews/" + postId + "/approve")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"资料完整\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/posts/" + postId)).andExpect(status().isOk());
        assertEquals("PUBLISHED", jdbc.queryForObject("SELECT status FROM posts WHERE id=?", String.class, postId));
    }

    @Test
    void rejectAppealAndApproveRestoresPost() throws Exception {
        String userToken = userLogin();
        long postId = createPost(userToken, "ADMIN-APPEAL-" + System.nanoTime());
        String adminToken = adminLogin("admin", "admin123");
        mvc.perform(post("/api/v1/admin/reviews/" + postId + "/reject")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reasonCode\":\"R07\",\"note\":\"含押金描述\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/posts/" + postId)).andExpect(status().isNotFound());
        MvcResult appealResult = mvc.perform(post("/api/v1/appeals")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"postId":%d,"reason":"误判，内容已修改","evidenceJson":"[]"}
                                """.formatted(postId)))
                .andExpect(status().isOk())
                .andReturn();
        long appealId = Long.parseLong(json(appealResult).path("data").path("appealId").asText());
        mvc.perform(get("/api/v1/admin/appeals?status=PENDING").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/admin/appeals/" + appealId + "/resolve")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approved\":true,\"note\":\"申诉通过\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/posts/" + postId)).andExpect(status().isOk());
        assertNull(jdbc.queryForObject("SELECT expire_at FROM posts WHERE id=?", java.sql.Timestamp.class, postId));
    }

    @Test
    void reportOfflineAndSpotCheckFailRemovePost() throws Exception {
        String userToken = userLogin();
        long postId = createPost(userToken, "ADMIN-REPORT-" + System.nanoTime());
        String adminToken = adminLogin("ops", "ops123");
        mvc.perform(post("/api/v1/admin/reviews/" + postId + "/approve")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
        MvcResult reportResult = mvc.perform(post("/api/v1/reports")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"postId\":%d,\"reason\":\"虚假招聘\",\"clientRequestId\":\"report-%d\"}".formatted(postId, System.nanoTime())))
                .andExpect(status().isOk())
                .andReturn();
        long reportId = Long.parseLong(json(reportResult).path("data").path("reportId").asText());
        mvc.perform(post("/api/v1/admin/reports/" + reportId + "/resolve")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"OFFLINE\",\"note\":\"核实违规\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/posts/" + postId)).andExpect(status().isNotFound());

        long secondPost = createPost(userToken, "ADMIN-SPOT-" + System.nanoTime());
        mvc.perform(post("/api/v1/admin/reviews/" + secondPost + "/approve")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/admin/spot-checks")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"postId\":%d,\"result\":\"FAIL\",\"note\":\"抽查不合格\"}".formatted(secondPost)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/posts/" + secondPost)).andExpect(status().isNotFound());
    }

    @Test
    void contentSafetyBlocksProhibitedPost() throws Exception {
        String userToken = userLogin();
        mvc.perform(post("/api/v1/posts")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"siteId\":2,\"categoryId\":1,\"title\":\"测试押金招聘\",\"content\":\"需要先交押金\",\"contactName\":\"测试\",\"contactPhone\":\"13800138000\",\"extraData\":\"{}\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void userTokenCannotAccessAdminReview() throws Exception {
        mvc.perform(get("/api/v1/admin/reviews/pending").header("Authorization", "Bearer " + userLogin()))
                .andExpect(status().isUnauthorized());
    }

    private String adminLogin(String username, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andReturn();
        return json(result).path("data").path("token").asText();
    }

    private String userLogin() throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"dev:admin-flow-user\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return json(result).path("data").path("token").asText();
    }

    private long createPost(String token, String title) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/posts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteId":2,"categoryId":1,"title":"%s","content":"正常招聘内容","contactName":"审核测试","contactPhone":"13800138000","addressText":"测试地址","extraData":"{}"}
                                """.formatted(title)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn();
        return Long.parseLong(json(result).path("data").path("postId").asText());
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}

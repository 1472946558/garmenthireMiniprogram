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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class OwnerPreviewTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired JdbcTemplate jdbc;

    @Test
    void ownerSeesPendingPostButPublicDoesNot() throws Exception {
        String userToken = userLogin("dev:owner-preview-pending");
        long postId = createPost(userToken, "OWNER PENDING");
        MvcResult owner = mvc.perform(get("/api/v1/posts/" + postId).header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.title").value("OWNER PENDING"))
                .andReturn();
        assertEquals(postId, json(owner).path("data").path("id").asLong());

        mvc.perform(get("/api/v1/posts/" + postId))
                .andExpect(status().isNotFound());

        approve(postId);
        mvc.perform(get("/api/v1/posts/" + postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));
    }

    @Test
    void ownerSeesRejectedPostButPublicDoesNot() throws Exception {
        String userToken = userLogin("dev:owner-preview-rejected");
        long postId = createPost(userToken, "OWNER REJECTED");
        String adminToken = adminLogin();
        mvc.perform(post("/api/v1/admin/reviews/" + postId + "/reject")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reasonCode\":\"R02\",\"note\":\"资料不完整\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/posts/" + postId).header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"));
        mvc.perform(get("/api/v1/posts/" + postId))
                .andExpect(status().isNotFound());
    }


    @Test
    void ownerSeesOfflineAndExpiredPostsButPublicDoesNot() throws Exception {
        String userToken = userLogin("dev:owner-preview-offline");
        long postId = createPost(userToken, "OWNER OFFLINE");
        approve(postId);
        mvc.perform(post("/api/v1/admin/posts/" + postId + "/offline")
                        .header("Authorization", "Bearer " + adminLogin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"验收下架\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/posts/" + postId).header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OFFLINE"));
        mvc.perform(get("/api/v1/posts/" + postId)).andExpect(status().isNotFound());

        long expiredId = createPost(userToken, "OWNER EXPIRED");
        approve(expiredId);
        jdbc.update("UPDATE posts SET status='EXPIRED', expire_at=TIMESTAMP '2000-01-01 00:00:00' WHERE id=?", expiredId);
        mvc.perform(get("/api/v1/posts/" + expiredId).header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("EXPIRED"));
        mvc.perform(get("/api/v1/posts/" + expiredId)).andExpect(status().isNotFound());
    }

    private long createPost(String token, String title) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/posts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"siteId\":2,\"categoryId\":1,\"title\":\"%s\",\"content\":\"owner preview content\",\"contactName\":\"owner\",\"contactPhone\":\"13800138000\",\"addressText\":\"测试地址\",\"extraData\":\"{}\"}".formatted(title)))
                .andExpect(status().isOk())
                .andReturn();
        return json(result).path("data").path("postId").asLong();
    }

    private void approve(long postId) throws Exception {
        mvc.perform(post("/api/v1/admin/reviews/" + postId + "/approve")
                        .header("Authorization", "Bearer " + adminLogin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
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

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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class PostCrudTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired JdbcTemplate jdbc;

    @Test
    void ownerCanUpdateAndDeleteOwnPost() throws Exception {
        String token = userLogin("dev:crud-user");
        long postId = createUserPost(token, "CRUD ORIGINAL");
        mvc.perform(put("/api/v1/posts/" + postId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteId":2,"categoryId":1,"title":"CRUD UPDATED","content":"更新后的正文内容","contactName":"测试","contactPhone":"13800138000","addressText":"测试地址","extraData":"{}"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"));
        mvc.perform(get("/api/v1/posts/" + postId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("CRUD UPDATED"));
        mvc.perform(delete("/api/v1/posts/" + postId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/posts/" + postId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/me/posts").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == " + postId + ")]").isEmpty());
    }

    @Test
    void adminCanCreateUpdateAndDeletePost() throws Exception {
        String token = adminLogin();
        MvcResult created = mvc.perform(post("/api/v1/admin/posts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteId":2,"categoryId":1,"title":"ADMIN POST","content":"后台发布正文","contactName":"平台","contactPhone":"13800138000","addressText":"平台地址","imagesJson":"[]","extraData":"{}"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long postId = json(created).path("data").asLong();
        assertNull(jdbc.queryForObject("SELECT expire_at FROM posts WHERE id=?", java.sql.Timestamp.class, postId));
        mvc.perform(get("/api/v1/admin/posts/" + postId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.data.title").value("ADMIN POST"));
        mvc.perform(put("/api/v1/admin/posts/" + postId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteId":2,"categoryId":1,"title":"ADMIN POST UPDATED","content":"后台修改正文","contactName":"平台","contactPhone":"13800138000","addressText":"平台地址","imagesJson":"[]","extraData":"{}"}
                                """))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/posts/" + postId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("ADMIN POST UPDATED"));
        mvc.perform(delete("/api/v1/admin/posts/" + postId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/posts/" + postId).header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    private long createUserPost(String token, String title) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/posts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"siteId\":2,\"categoryId\":1,\"title\":\"%s\",\"content\":\"原始正文内容\",\"contactName\":\"测试\",\"contactPhone\":\"13800138000\",\"addressText\":\"测试地址\",\"extraData\":\"{}\"}".formatted(title)))
                .andExpect(status().isOk())
                .andReturn();
        return json(result).path("data").path("postId").asLong();
    }

    private String userLogin(String code) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"%s\"}".formatted(code)))
                .andExpect(status().isOk())
                .andReturn();
        return json(result).path("data").path("token").asText();
    }

    private String adminLogin() throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return json(result).path("data").path("token").asText();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}

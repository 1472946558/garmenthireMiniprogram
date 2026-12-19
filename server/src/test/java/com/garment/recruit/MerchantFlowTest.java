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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class MerchantFlowTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired JdbcTemplate jdbc;

    @Test
    void allowlistedPhoneIsMerchantAndCanApprovePosts() throws Exception {
        String author = login("dev:merchant-author");
        String authorPhone = bindPhone(author, "13800138000");
        long postId = createPost(author);

        String owner = login("dev:merchant-owner");
        bindPhone(owner, "15118831785");
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.merchantRole").value("OWNER"));
        mvc.perform(get("/api/v1/merchant/me").header("Authorization", "Bearer " + owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("OWNER"));
        mvc.perform(get("/api/v1/merchant/posts").header("Authorization", "Bearer " + owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].contactPhone").exists());
        mvc.perform(post("/api/v1/merchant/posts/" + postId + "/approve")
                        .header("Authorization", "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/posts/" + postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));
        assertNull(jdbc.queryForObject("SELECT expire_at FROM posts WHERE id=?", java.sql.Timestamp.class, postId));
        if (!authorPhone.equals("13800138000")) throw new AssertionError("phone binding failed");
    }

    private long createPost(String token) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/posts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteId":2,"categoryId":1,"title":"商家审核测试","content":"正常招聘内容","contactName":"测试","contactPhone":"13800138000","addressText":"测试地址","extraData":"{}"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        return json(result).path("data").path("postId").asLong();
    }

    private String bindPhone(String token, String phone) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/phone")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"%s\"}".formatted(phone)))
                .andExpect(status().isOk())
                .andReturn();
        return json(result).path("data").path("phone").asText();
    }

    private String login(String code) throws Exception {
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

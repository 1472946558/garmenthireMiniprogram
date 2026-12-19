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

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class PostValidationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper objectMapper;

    @Test
    void promotionContactIsRequiredWhileOtherContactFieldsRemainOptional() throws Exception {
        String token = login();
        List<Long> categoryIds = jdbc.query("SELECT c.id FROM categories c WHERE c.enabled=TRUE ORDER BY c.id", (rs, row) -> rs.getLong(1));
        for (Long categoryId : categoryIds) {
            boolean promotion = "PROMOTION".equals(jdbc.queryForObject("SELECT code FROM categories WHERE id=?", String.class, categoryId));
            mvc.perform(post("/api/v1/posts")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"siteId":2,"categoryId":%d,"content":"只有正文，没有标题、联系人、电话和地址","extraData":"{}"}
                                    """.formatted(categoryId)))
                    .andExpect(status().is(promotion ? 400 : 200));
            if (promotion) {
                mvc.perform(post("/api/v1/posts")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"siteId":2,"categoryId":%d,"content":"商业推广正文","contactName":"推广联系人","extraData":"{}"}
                                        """.formatted(categoryId)))
                        .andExpect(status().isOk());
            }
        }
    }

    @Test
    void resumeAddressIsDiscardedAndPromotionContactIsStored() throws Exception {
        String token = login();
        long resumeCategory = jdbc.queryForObject("SELECT id FROM categories WHERE code='RESUME'", Long.class);
        long promotionCategory = jdbc.queryForObject("SELECT id FROM categories WHERE code='PROMOTION'", Long.class);
        MvcResult resume = mvc.perform(post("/api/v1/posts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteId":2,"categoryId":%d,"content":"个人介绍","contactName":"求职者","addressText":"不应保存的地址","extraData":"{}"}
                                """.formatted(resumeCategory)))
                .andExpect(status().isOk()).andReturn();
        long resumeId = json(resume).path("data").path("postId").asLong();
        assertEquals("", jdbc.queryForObject("SELECT address_text FROM posts WHERE id=?", String.class, resumeId));

        MvcResult promotion = mvc.perform(post("/api/v1/posts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteId":2,"categoryId":%d,"content":"商业推广正文","contactName":"推广联系人","extraData":"{}"}
                                """.formatted(promotionCategory)))
                .andExpect(status().isOk()).andReturn();
        long promotionId = json(promotion).path("data").path("postId").asLong();
        assertEquals("推广联系人", jdbc.queryForObject("SELECT contact_name FROM posts WHERE id=?", String.class, promotionId));
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String login() throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"dev:post-validation\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.path("data").path("token").asText();
    }
}

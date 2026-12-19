package com.garment.recruit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.garment.recruit.post.PostAutoApproveService;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = "app.auto-approve-low-risk=true")
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class AutoApprovePermanentRecruitTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper objectMapper;
    @Autowired PostAutoApproveService autoApproveService;

    @Test
    void autoApprovedRecruitNeverExpiresWhileOtherCategoriesStillExpire() throws Exception {
        String token = login("dev:auto-permanent");
        bindPhone(token, "13800138066");

        long recruitId = createPending(token, 1, "AUTO-PERMANENT-RECRUIT");
        assertTrue(autoApproveService.tryApprove(recruitId, owner(recruitId), pendingRevision(recruitId),
                "AUTO-PERMANENT-RECRUIT", "自动通过的招工信息正文", "PASS", "[]", null));
        assertEqualsPublishedAndExpiry(recruitId, null);

        long rentId = createPending(token, 2, "AUTO-EXPIRING-RENT");
        assertTrue(autoApproveService.tryApprove(rentId, owner(rentId), pendingRevision(rentId),
                "AUTO-EXPIRING-RENT", "自动通过的出租转让信息正文", "PASS", "[]", null));
        assertEqualsPublishedAndExpiry(rentId, Timestamp.from(java.time.Instant.now().plusSeconds(60)));
    }

    private void assertEqualsPublishedAndExpiry(long postId, Timestamp expected) {
        if (expected == null) {
            assertNull(jdbc.queryForObject("SELECT expire_at FROM posts WHERE id=?", Timestamp.class, postId));
        } else {
            Timestamp actual = jdbc.queryForObject("SELECT expire_at FROM posts WHERE id=?", Timestamp.class, postId);
            assertNotNull(actual);
            assertTrue(actual.after(expected));
        }
        assertEquals("PUBLISHED", jdbc.queryForObject("SELECT status FROM posts WHERE id=?", String.class, postId));
    }

    private long createPending(String token, long categoryId, String title) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/posts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteId":3,"categoryId":%d,"title":"%s","content":"%s正文内容","contactName":"测试联系人","contactPhone":"13800138066","extraData":"{}"}
                                """.formatted(categoryId, title, title)))
                .andExpect(status().isOk()).andReturn();
        return json(result).path("data").path("postId").asLong();
    }

    private long owner(long postId) {
        return jdbc.queryForObject("SELECT user_id FROM posts WHERE id=?", Long.class, postId);
    }

    private long pendingRevision(long postId) {
        return jdbc.queryForObject("SELECT pending_revision_id FROM posts WHERE id=?", Long.class, postId);
    }

    private void bindPhone(String token, String phone) throws Exception {
        mvc.perform(post("/api/v1/auth/phone").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + phone + "\"}"))
                .andExpect(status().isOk());
    }

    private String login(String code) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return json(result).path("data").path("token").asText();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}

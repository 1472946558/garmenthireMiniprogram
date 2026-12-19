package com.garment.recruit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.garment.recruit.post.PostExpiryScheduler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = "app.upload-dir=/tmp/garment-test-uploads")
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class MediaExpiryTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper objectMapper;
    @Autowired PostExpiryScheduler expiryScheduler;

    @Test
    void uploadImageAndPublishWithThirtyDayExpiry() throws Exception {
        String token = userLogin("dev:media-user");
        MockMultipartFile file = new MockMultipartFile("file", "test.png", "image/png", new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47});
        MvcResult upload = mvc.perform(multipart("/api/v1/uploads")
                        .file(file)
                        .param("mediaType", "image")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.url").value(org.hamcrest.Matchers.startsWith("/uploads/")))
                .andReturn();
        String imageUrl = json(upload).path("data").path("url").asText();

        long postId = createPost(token, 2, "MEDIA-" + System.nanoTime(),
                "[" + "\"" + imageUrl + "\"]", "PLAIN", "带图片的正常信息");
        Timestamp expireAt = jdbc.queryForObject("SELECT expire_at FROM posts WHERE id=?", Timestamp.class, postId);
        assertNotNull(expireAt);
        assertTrue(expireAt.toInstant().isAfter(Instant.now().plus(29, ChronoUnit.DAYS)));

        String admin = adminLogin();
        mvc.perform(post("/api/v1/admin/reviews/" + postId + "/approve")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/posts/" + postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.images[0]").value(imageUrl))
                .andExpect(jsonPath("$.data.expireAt").isNotEmpty());
    }

    @Test
    void richTextIsSanitizedAndPlainTextIsProvided() throws Exception {
        String token = userLogin("dev:media-rich-user");
        long postId = createPost(token, 2, "RICH-" + System.nanoTime(), "[]", "RICH",
                "<p>Hello <strong>world</strong><script>alert(1)</script></p>");
        String content = jdbc.queryForObject("SELECT content FROM posts WHERE id=?", String.class, postId);
        assertFalse(content.contains("<script>"));
        assertTrue(content.contains("<strong>world</strong>") || content.contains("<strong>"));
        String admin = adminLogin();
        mvc.perform(post("/api/v1/admin/reviews/" + postId + "/approve")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/posts/" + postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.contentFormat").value("RICH"))
                .andExpect(jsonPath("$.data.contentText").value(org.hamcrest.Matchers.containsString("Hello world")));
    }

    @Test
    void expiredPostIsHiddenAndCanBeRenewed() throws Exception {
        String token = userLogin("dev:media-expire-user");
        long postId = createPost(token, 2, "EXPIRE-" + System.nanoTime(), "[]", "PLAIN", "即将过期的信息");
        String admin = adminLogin();
        mvc.perform(post("/api/v1/admin/reviews/" + postId + "/approve")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
        jdbc.update("UPDATE posts SET expire_at=? WHERE id=?", Timestamp.from(Instant.now().minusSeconds(10)), postId);
        expiryScheduler.expireDuePosts();
        assertEquals("EXPIRED", jdbc.queryForObject("SELECT status FROM posts WHERE id=?", String.class, postId));
        mvc.perform(get("/api/v1/posts/" + postId)).andExpect(status().isNotFound());

        mvc.perform(get("/api/v1/me/posts").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].status").value("EXPIRED"));
        mvc.perform(post("/api/v1/posts/" + postId + "/renew").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"));
        assertEquals("PENDING", jdbc.queryForObject("SELECT status FROM posts WHERE id=?", String.class, postId));

        mvc.perform(post("/api/v1/admin/reviews/" + postId + "/approve")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/posts/" + postId)).andExpect(status().isOk());
    }

    @Test
    void recruitPostIsPermanentAndSchedulerCannotExpireIt() throws Exception {
        String token = userLogin("dev:media-permanent-user");
        long postId = createPost(token, 1, "PERMANENT-" + System.nanoTime(), "[]", "PLAIN", "长期有效的招工信息");
        String admin = adminLogin();
        mvc.perform(post("/api/v1/admin/reviews/" + postId + "/approve")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
        Timestamp expireAt = jdbc.queryForObject("SELECT expire_at FROM posts WHERE id=?", Timestamp.class, postId);
        assertNull(expireAt);
        mvc.perform(get("/api/v1/posts/" + postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.expireAt").value(org.hamcrest.Matchers.nullValue()));

        // Simulate legacy data and ensure the scheduler itself also refuses to expire recruitment.
        jdbc.update("UPDATE posts SET expire_at=? WHERE id=?", Timestamp.from(Instant.now().minusSeconds(10)), postId);
        expiryScheduler.expireDuePosts();
        assertEquals("PUBLISHED", jdbc.queryForObject("SELECT status FROM posts WHERE id=?", String.class, postId));
        jdbc.update("UPDATE posts SET expire_at=NULL WHERE id=?", postId);
    }

    private long createPost(String token, long categoryId, String title, String imagesJson, String contentFormat, String content) throws Exception {
        String body = """
                {"siteId":2,"categoryId":%d,"title":"%s","content":"%s","contentFormat":"%s","imagesJson":"%s",
                 "contactName":"媒体测试","contactPhone":"13800138000","addressText":"测试地址","extraData":"{}"}
                """.formatted(categoryId, title, content.replace("\"", "\\\""), contentFormat, imagesJson.replace("\"", "\\\""));
        MvcResult result = mvc.perform(post("/api/v1/posts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn();
        if (result.getResponse().getStatus() != 200) {
            throw new AssertionError("create failed HTTP " + result.getResponse().getStatus() + " body=" + result.getResponse().getContentAsString() + " request=" + body);
        }
        return Long.parseLong(json(result).path("data").path("postId").asText());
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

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
class CertificationFlowTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper objectMapper;

    @Test
    void certificationApprovalShowsBadgeOnPosts() throws Exception {
        String userToken = userLogin("dev:cert-user");
        mvc.perform(post("/api/v1/certifications")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"REAL_NAME","realName":"测试实名","idNo":"440000199001011234","contactPhone":"13800138000"}
                                """))
                .andExpect(status().isOk());
        assertEquals("PENDING", jdbc.queryForObject("SELECT status FROM user_certifications WHERE user_id=(SELECT id FROM users WHERE openid='cert-user') ORDER BY id DESC LIMIT 1", String.class));

        String adminToken = adminLogin();
        mvc.perform(get("/api/v1/admin/certifications?status=PENDING").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].type").value("REAL_NAME"));
        long certId = jdbc.queryForObject("SELECT id FROM user_certifications WHERE user_id=(SELECT id FROM users WHERE openid='cert-user') ORDER BY id DESC LIMIT 1", Long.class);
        mvc.perform(post("/api/v1/admin/certifications/" + certId + "/review")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approved\":true,\"note\":\"资料完整\"}"))
                .andExpect(status().isOk());
        assertEquals("REAL_NAME", jdbc.queryForObject("SELECT cert_badges FROM users WHERE openid='cert-user'", String.class));

        long postId = createApprovedPost(userToken, "CERT-BADGE-" + System.nanoTime());
        mvc.perform(get("/api/v1/posts/" + postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.certBadges").value("REAL_NAME"));
    }

    @Test
    void certificationRejectAndMyList() throws Exception {
        String userToken = userLogin("dev:cert-reject-user");
        mvc.perform(post("/api/v1/certifications")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"ENTERPRISE\",\"companyName\":\"测试公司\",\"creditCode\":\"91440000TEST\",\"licenseUrl\":\"/uploads/test.png\",\"contactPhone\":\"13800138000\"}"))
                .andExpect(status().isOk());
        long certId = jdbc.queryForObject("SELECT id FROM user_certifications WHERE user_id=(SELECT id FROM users WHERE openid='cert-reject-user') ORDER BY id DESC LIMIT 1", Long.class);
        String adminToken = adminLogin();
        mvc.perform(post("/api/v1/admin/certifications/" + certId + "/review")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approved\":false,\"note\":\"营业执照不清晰\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/me/certifications").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].status").value("REJECTED"))
                .andExpect(jsonPath("$.data[0].rejectReason").value("营业执照不清晰"));
    }

    private long createApprovedPost(String token, String title) throws Exception {
        MvcResult created = mvc.perform(post("/api/v1/posts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"siteId\":2,\"categoryId\":1,\"title\":\"%s\",\"content\":\"认证标签测试\",\"contactName\":\"认证测试\",\"contactPhone\":\"13800138000\",\"addressText\":\"测试地址\",\"extraData\":\"{}\"}".formatted(title)))
                .andExpect(status().isOk())
                .andReturn();
        long postId = Long.parseLong(json(created).path("data").path("postId").asText());
        mvc.perform(post("/api/v1/admin/reviews/" + postId + "/approve")
                        .header("Authorization", "Bearer " + adminLogin())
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

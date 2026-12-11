package com.garment.recruit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class CategoryFieldTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;

    @Test
    void adminCanManageCategoryFieldsAndPublicCanRead() throws Exception {
        String admin = adminLogin();
        mvc.perform(get("/api/v1/admin/category-fields?categoryId=1").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].key").value("jobPosition"));

        MvcResult created = mvc.perform(post("/api/v1/admin/category-fields")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId":1,"fieldKey":"testField","label":"测试字段","fieldType":"TEXT","required":true,"placeholder":"请输入","options":[],"sortOrder":99,"enabled":true}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long id = json(created).path("data").asLong();

        mvc.perform(get("/api/v1/categories/1/fields"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.key == 'testField')].label").value("测试字段"));

        mvc.perform(put("/api/v1/admin/category-fields/" + id)
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId":1,"fieldKey":"testField","label":"测试字段改","fieldType":"TEXTAREA","required":false,"placeholder":"改","options":[],"sortOrder":98,"enabled":true}
                                """))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/categories/1/fields"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.key == 'testField')].label").value("测试字段改"));

        mvc.perform(delete("/api/v1/admin/category-fields/" + id).header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/categories/1/fields"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.key == 'testField')]").isEmpty());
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

package com.apsonic.backend.modules.product;

import com.apsonic.backend.BaseIntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A product's French/Chinese text round-trips through create and update, same as a category's does. */
class ProductTranslationIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;

    private String token() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "usernameOrEmail", BOOTSTRAP_ADMIN_USERNAME, "password", BOOTSTRAP_ADMIN_PASSWORD));
        String response = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).at("/data/accessToken").asText();
    }

    private static String uniqueSlug() {
        return "t-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private long createCategory(String token) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("slug", uniqueSlug());
        body.put("nameEn", "Test Category");
        body.put("parentType", "two-wheeler");
        body.put("brand", "apsonic");
        String response = mockMvc.perform(post("/api/v1/admin/categories").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).at("/data/id").asLong();
    }

    private Map<String, Object> product(String slug, long categoryId) {
        Map<String, Object> body = new HashMap<>();
        body.put("slug", slug);
        body.put("modelName", "Test " + slug);
        body.put("modelNameFr", "Essai " + slug);
        body.put("modelNameZh", "测试 " + slug);
        body.put("categoryId", categoryId);
        body.put("coverImageUrl", "/uploads/cover.png");
        body.put("storyTitleFr", "Titre");
        body.put("storyTitleZh", "标题");
        return body;
    }

    @Test
    void createsAndReadsBackFrenchAndChineseText() throws Exception {
        String token = token();
        long categoryId = createCategory(token);
        String slug = uniqueSlug();

        String response = mockMvc.perform(post("/api/v1/admin/products").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(product(slug, categoryId))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.modelNameFr").value("Essai " + slug))
                .andExpect(jsonPath("$.data.modelNameZh").value("测试 " + slug))
                .andExpect(jsonPath("$.data.storyTitleFr").value("Titre"))
                .andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(response).at("/data/id").asLong();

        mockMvc.perform(put("/api/v1/admin/products/" + id).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("storyTitleZh", "更新的标题"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.storyTitleZh").value("更新的标题"))
                .andExpect(jsonPath("$.data.modelNameFr").value("Essai " + slug)); // untouched fields survive a partial update
    }
}

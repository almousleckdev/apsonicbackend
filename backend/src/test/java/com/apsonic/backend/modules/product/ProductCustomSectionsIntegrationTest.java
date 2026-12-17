package com.apsonic.backend.modules.product;

import com.apsonic.backend.BaseIntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A product's custom_sections is validated with the same page-builder validator /admin/pages uses. */
class ProductCustomSectionsIntegrationTest extends BaseIntegrationTest {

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

    private Map<String, Object> baseProduct(String slug, long categoryId) {
        Map<String, Object> body = new HashMap<>();
        body.put("slug", slug);
        body.put("modelName", "Test " + slug);
        body.put("categoryId", categoryId);
        body.put("coverImageUrl", "/uploads/cover.png");
        return body;
    }

    @Test
    void savesAValidSectionList() throws Exception {
        String token = token();
        long categoryId = createCategory(token);
        Map<String, Object> body = baseProduct(uniqueSlug(), categoryId);
        body.put("customSections", List.of(Map.of(
                "id", UUID.randomUUID().toString(), "type", "rich-text", "hidden", false,
                "style", Map.of(), "content", Map.of("body", Map.of("en", "Hello")))));

        mockMvc.perform(post("/api/v1/admin/products").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.customSections[0].type").value("rich-text"));
    }

    @Test
    void rejectsAnUnknownSectionType() throws Exception {
        String token = token();
        long categoryId = createCategory(token);
        Map<String, Object> body = baseProduct(uniqueSlug(), categoryId);
        body.put("customSections", List.of(Map.of(
                "id", UUID.randomUUID().toString(), "type", "notARealSectionType", "hidden", false,
                "style", Map.of(), "content", Map.of())));

        mockMvc.perform(post("/api/v1/admin/products").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest());
    }
}

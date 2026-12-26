package com.apsonic.backend.modules.trash;

import com.apsonic.backend.BaseIntegrationTest;
import com.apsonic.backend.modules.trash.scheduler.TrashCleanupScheduler;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TrashIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private TrashCleanupScheduler cleanup;

    private static RequestPostProcessor admin(String... extraAuthorities) {
        var authorities = new java.util.ArrayList<SimpleGrantedAuthority>();
        authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
        for (String a : extraAuthorities) authorities.add(new SimpleGrantedAuthority(a));
        return user("trash-admin").authorities(authorities);
    }

    @Test
    void deletedAccountsNeedThePermissionToManageUsers() throws Exception {
        for (String type : new String[]{"users", "USERS"}) {
            mockMvc.perform(get("/api/v1/admin/trash/" + type).with(admin())).andExpect(status().isForbidden());
            mockMvc.perform(post("/api/v1/admin/trash/" + type + "/999999/restore").header("X-Requested-With", "XMLHttpRequest")
                    .with(admin())).andExpect(status().isForbidden());
            mockMvc.perform(delete("/api/v1/admin/trash/" + type + "/999999").header("X-Requested-With", "XMLHttpRequest")
                    .with(admin())).andExpect(status().isForbidden());
            mockMvc.perform(delete("/api/v1/admin/trash/" + type + "/clear").header("X-Requested-With", "XMLHttpRequest")
                    .with(admin())).andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/api/v1/admin/trash/users").with(admin("MANAGE_USERS"))).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/admin/trash/products").with(admin())).andExpect(status().isOk());
    }

    @Test
    void aProductNameStillInTheTrashCanBeUsedAgain() throws Exception {
        String login = mapper.writeValueAsString(Map.of("usernameOrEmail", BOOTSTRAP_ADMIN_USERNAME, "password", BOOTSTRAP_ADMIN_PASSWORD));
        String token = mapper.readTree(mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(login))
                .andReturn().getResponse().getContentAsString()).at("/data/accessToken").asText();
        Long category = jdbc.queryForObject("SELECT id FROM categories WHERE slug = 'street'", Long.class);
        String model = "REUSE-" + UUID.randomUUID().toString().substring(0, 8);
        String body = mapper.writeValueAsString(Map.of("modelName", model, "categoryId", category, "coverImageUrl", "/uploads/x.png"));

        String first = mockMvc.perform(post("/api/v1/admin/products").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString();
        mockMvc.perform(delete("/api/v1/admin/products/" + mapper.readTree(first).at("/data/id").asLong())
                .header("Authorization", "Bearer " + token)).andExpect(status().is2xxSuccessful());

        String second = mockMvc.perform(post("/api/v1/admin/products").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString();
        assertThat(mapper.readTree(second).at("/data/slug").asText()).startsWith(model.toLowerCase() + "-");
    }

    @Test
    void oldServicePageItemsAreCleanedUpAndRecentOnesKept() {
        for (String age : new String[]{"4 months", "1 month"}) {
            jdbc.update("INSERT INTO service_faqs (question_en, answer_en, deleted, deleted_at) VALUES (?, 'a', true, NOW() - CAST(? AS INTERVAL))",
                    "trash-test " + age, age);
        }
        cleanup.cleanupOldTrashItems();
        assertThat(jdbc.queryForList("SELECT question_en FROM service_faqs WHERE question_en LIKE 'trash-test %'", String.class))
                .containsExactly("trash-test 1 month");
    }
}

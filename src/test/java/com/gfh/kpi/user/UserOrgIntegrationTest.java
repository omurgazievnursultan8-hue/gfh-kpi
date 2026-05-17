package com.gfh.kpi.user;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gfh.kpi.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

class UserOrgIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    ObjectMapper objectMapper;

    private long createUnit(String nameRu, Long parentId) throws Exception {
        String body = "{\"name_ru\":\"" + nameRu + "\",\"name_kg\":\"" + nameRu
                + "\",\"type\":\"BLOCK\""
                + (parentId != null ? ",\"parent_id\":" + parentId : "") + "}";
        MvcResult result = mockMvc.perform(post("/api/v1/org/units")
                        .with(as(1L, "ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }

    @Test
    void adminCreatesOrgUnitAndUser() throws Exception {
        long unitId = createUnit("Block-Alpha", null);

        String userBody = "{\"full_name\":\"Jane Doe\",\"email\":\"jane@gfh.local\","
                + "\"role\":\"EMPLOYEE\",\"unit_id\":" + unitId + "}";
        mockMvc.perform(post("/api/v1/users")
                        .with(as(1L, "ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(userBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("jane@gfh.local"))
                .andExpect(jsonPath("$.is_active").value(true));
    }

    @Test
    void listUsersIsPaginated() throws Exception {
        mockMvc.perform(get("/api/v1/users?page=0&size=20").with(as(1L, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").exists())
                .andExpect(jsonPath("$.size").value(20));
    }

    @Test
    void nonAdminCannotListUsers() throws Exception {
        mockMvc.perform(get("/api/v1/users").with(as(2L, "EMPLOYEE")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void rejectsCyclicReparenting() throws Exception {
        long parent = createUnit("Cyc-Parent", null);
        long child = createUnit("Cyc-Child", parent);

        mockMvc.perform(put("/api/v1/org/units/" + parent)
                        .with(as(1L, "ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parent_id\":" + child + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CYCLE_DETECTED"));
    }

    @Test
    void rejectsDeletingNonEmptyUnit() throws Exception {
        long parent = createUnit("Del-Parent", null);
        createUnit("Del-Child", parent);

        mockMvc.perform(delete("/api/v1/org/units/" + parent)
                        .with(as(1L, "ADMIN")).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORG_UNIT_NOT_EMPTY"));
    }

    @Test
    void deactivateThenActivateUser() throws Exception {
        String userBody = "{\"full_name\":\"Bob\",\"email\":\"bob@gfh.local\",\"role\":\"EMPLOYEE\"}";
        MvcResult created = mockMvc.perform(post("/api/v1/users")
                        .with(as(1L, "ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(userBody))
                .andExpect(status().isCreated())
                .andReturn();
        long id = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(put("/api/v1/users/" + id + "/deactivate")
                        .with(as(1L, "ADMIN")).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.is_active").value(false));

        mockMvc.perform(put("/api/v1/users/" + id + "/activate")
                        .with(as(1L, "ADMIN")).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.is_active").value(true));
    }
}

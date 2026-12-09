package com.xmasauction.controller;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Spec: specs/005-manage-players.md
@SpringBootTest(properties = "admin.token=secret-token")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ManagePlayersApiTest {
    @Autowired
    MockMvc mvc;
    String rob;
    String robToken;

    @BeforeEach
    void setUp() throws Exception {
        mvc.perform(admin(put("/api/admin/settings")).content("{\"startingBalance\": 100}"));
        String body = mvc.perform(post("/api/players").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"Uncle Rob\", \"pin\": \"1111\"}")).andReturn().getResponse().getContentAsString();
        rob = JsonPath.read(body, "$.id");
        robToken = JsonPath.read(body, "$.sessionToken");
    }

    // AC-005-1
    @Test
    void renames() throws Exception {
        mvc.perform(admin(patch("/api/admin/players/" + rob)).content("{\"name\": \"Uncle Robert\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(rob))
                .andExpect(jsonPath("$.name").value("Uncle Robert"))
                .andExpect(jsonPath("$.balance").value(100))
                .andExpect(jsonPath("$.out").value(false));
    }

    // AC-005-2
    @Test
    void renameNeedsAStringName() throws Exception {
        mvc.perform(admin(patch("/api/admin/players/" + rob)).content("{\"name\": 5}")).andExpect(status().isBadRequest());
    }

    // AC-005-3
    @Test
    void setsAPin() throws Exception {
        mvc.perform(admin(put("/api/admin/players/" + rob + "/pin")).content("{\"pin\": \"1234\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/players/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Uncle Rob\", \"pin\": \"1234\"}"))
                .andExpect(status().isOk());
    }

    // AC-005-4
    @Test
    void removes() throws Exception {
        mvc.perform(admin(delete("/api/admin/players/" + rob))).andExpect(status().isNoContent());
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + robToken)).andExpect(status().isUnauthorized());
    }

    // AC-005-6
    @Test
    void unknownIdIs404() throws Exception {
        mvc.perform(admin(patch("/api/admin/players/nobody")).content("{\"name\": \"X\"}")).andExpect(status().isNotFound());
        mvc.perform(admin(put("/api/admin/players/nobody/pin")).content("{\"pin\": \"1234\"}")).andExpect(status().isNotFound());
        mvc.perform(admin(delete("/api/admin/players/nobody"))).andExpect(status().isNotFound());
    }

    // AC-005-7
    @Test
    void newAuction() throws Exception {
        mvc.perform(admin(post("/api/admin/new-auction")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("LOBBY"))
                .andExpect(jsonPath("$.startingBalance").value(100));
        mvc.perform(admin(get("/api/admin/game"))).andExpect(jsonPath("$.players").isEmpty());
        mvc.perform(post("/api/admin/new-auction")).andExpect(status().isUnauthorized());
    }

    private static MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder req) {
        return req.header("X-Admin-Token", "secret-token").contentType(MediaType.APPLICATION_JSON);
    }
}

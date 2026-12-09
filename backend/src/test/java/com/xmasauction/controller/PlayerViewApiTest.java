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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Spec: specs/003-player-view.md
@SpringBootTest(properties = "admin.token=secret-token")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class PlayerViewApiTest {
    @Autowired
    MockMvc mvc;
    String token;

    @BeforeEach
    void setUp() throws Exception {
        mvc.perform(put("/api/admin/settings").header("X-Admin-Token", "secret-token")
                .contentType(MediaType.APPLICATION_JSON).content("{\"startingBalance\": 100}"));
        String body = mvc.perform(post("/api/players").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"Grandma\", \"pin\": \"4821\"}")).andReturn().getResponse().getContentAsString();
        token = JsonPath.read(body, "$.sessionToken");
    }

    // AC-003-1
    @Test
    void logsIn() throws Exception {
        mvc.perform(post("/api/players/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \" grandma\", \"pin\": \"4821\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionToken").value(token))
                .andExpect(jsonPath("$.name").value("Grandma"))
                .andExpect(jsonPath("$.balance").value(100));
    }

    // AC-003-2
    @Test
    void wrongPinIs401() throws Exception {
        mvc.perform(post("/api/players/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Grandma\", \"pin\": \"0000\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Name or PIN is wrong"));
    }

    // AC-003-3
    @Test
    void meWithBearerToken() throws Exception {
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Grandma"))
                .andExpect(jsonPath("$.balance").value(100))
                .andExpect(jsonPath("$.startingBalance").value(100))
                .andExpect(jsonPath("$.giftsWon").value(0));
    }

    // AC-003-4
    @Test
    void missingOrWrongTokenIs401() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/board")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").header("Authorization", "Bearer wrong")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/board").header("Authorization", "Bearer wrong")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").header("Authorization", token)).andExpect(status().isUnauthorized());
    }

    // AC-003-5
    @Test
    void boardHasNoBalances() throws Exception {
        mvc.perform(get("/api/board").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Grandma"))
                .andExpect(jsonPath("$[0].out").value(false))
                .andExpect(jsonPath("$[0].balance").doesNotExist())
                .andExpect(jsonPath("$[0].id").doesNotExist());
    }
}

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

// Spec: specs/004-undo-and-reset.md
@SpringBootTest(properties = "admin.token=secret-token")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class UndoAndResetApiTest {
    @Autowired
    MockMvc mvc;
    String may;

    @BeforeEach
    void setUp() throws Exception {
        mvc.perform(admin(put("/api/admin/settings")).content("{\"startingBalance\": 100}"));
        String body = mvc.perform(post("/api/players").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"Aunt May\", \"pin\": \"1111\"}")).andReturn().getResponse().getContentAsString();
        may = JsonPath.read(body, "$.id");
        mvc.perform(admin(post("/api/admin/start")));
    }

    // AC-004-1
    @Test
    void undoEndpointRefunds() throws Exception {
        mvc.perform(admin(post("/api/admin/sales")).content("{\"playerId\": \"" + may + "\", \"amount\": 40}"));

        mvc.perform(admin(post("/api/admin/sales/undo")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playerId").value(may))
                .andExpect(jsonPath("$.amount").value(40))
                .andExpect(jsonPath("$.balanceAfter").value(100));
    }

    // AC-004-2
    @Test
    void undoWithNoSalesIs409() throws Exception {
        mvc.perform(admin(post("/api/admin/sales/undo")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("No sales to undo"));
    }

    // AC-004-4
    @Test
    void adminGameHasLastSale() throws Exception {
        mvc.perform(admin(get("/api/admin/game"))).andExpect(jsonPath("$.lastSale").isEmpty());
        mvc.perform(admin(post("/api/admin/sales")).content("{\"playerId\": \"" + may + "\", \"amount\": 40}"));

        mvc.perform(admin(get("/api/admin/game")))
                .andExpect(jsonPath("$.lastSale.name").value("Aunt May"))
                .andExpect(jsonPath("$.lastSale.amount").value(40))
                .andExpect(jsonPath("$.lastSale.playerId").value(may))
                .andExpect(jsonPath("$.lastSale.saleId").isNotEmpty());
    }

    // AC-004-5
    @Test
    void settingsResetsOverHttp() throws Exception {
        mvc.perform(admin(post("/api/admin/sales")).content("{\"playerId\": \"" + may + "\", \"amount\": 40}"));

        mvc.perform(admin(put("/api/admin/settings")).content("{\"startingBalance\": 150}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("LOBBY"));
        mvc.perform(admin(get("/api/admin/game")))
                .andExpect(jsonPath("$.players[0].balance").value(150))
                .andExpect(jsonPath("$.lastSale").isEmpty());
    }

    private static MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder req) {
        return req.header("X-Admin-Token", "secret-token").contentType(MediaType.APPLICATION_JSON);
    }
}

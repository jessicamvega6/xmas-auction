package com.xmasauction.controller;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Spec: specs/002-start-and-record-sale.md
@SpringBootTest(properties = "admin.token=secret-token")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class StartAndSaleApiTest {
    @Autowired
    MockMvc mvc;
    String rob;

    @BeforeEach
    void setUp() throws Exception {
        admin(put("/api/admin/settings"), "{\"startingBalance\": 80}");
        String body = mvc.perform(post("/api/players").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"Uncle Rob\", \"pin\": \"1111\"}")).andReturn().getResponse().getContentAsString();
        rob = JsonPath.read(body, "$.id");
    }

    // AC-002-1
    @Test
    void startReturnsStarted() throws Exception {
        admin(post("/api/admin/start"), null).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("STARTED"));
    }

    // AC-002-4
    @Test
    void joinAfterStartIsRefused() throws Exception {
        admin(post("/api/admin/start"), null);

        mvc.perform(post("/api/players").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Late\", \"pin\": \"2222\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Joining is closed"));
    }

    // AC-002-6
    @Test
    void recordsASale() throws Exception {
        admin(post("/api/admin/start"), null);

        admin(post("/api/admin/sales"), "{\"playerId\": \"" + rob + "\", \"amount\": 25}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.saleId").isNotEmpty())
                .andExpect(jsonPath("$.playerId").value(rob))
                .andExpect(jsonPath("$.amount").value(25))
                .andExpect(jsonPath("$.balanceAfter").value(55));
        admin(get("/api/admin/game"), null).andExpect(jsonPath("$.players[0].balance").value(55));
    }

    // AC-002-7
    @ParameterizedTest
    @ValueSource(strings = {"0", "5.5", "\"5\"", "null"})
    void amountMustBeAWholeNumber(String amount) throws Exception {
        admin(post("/api/admin/start"), null);

        admin(post("/api/admin/sales"), "{\"playerId\": \"" + rob + "\", \"amount\": " + amount + "}")
                .andExpect(status().isBadRequest());
        admin(post("/api/admin/sales"), "{\"playerId\": \"" + rob + "\"}").andExpect(status().isBadRequest());
        admin(get("/api/admin/game"), null).andExpect(jsonPath("$.players[0].balance").value(80));
    }

    // AC-002-8
    @Test
    void tooMuchIsAConflict() throws Exception {
        admin(post("/api/admin/start"), null);

        admin(post("/api/admin/sales"), "{\"playerId\": \"" + rob + "\", \"amount\": 81}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Uncle Rob only has $80"));
    }

    // AC-002-9
    @Test
    void noSalesBeforeStart() throws Exception {
        admin(post("/api/admin/sales"), "{\"playerId\": \"" + rob + "\", \"amount\": 5}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Game hasn't started"));
    }

    // AC-002-10
    @Test
    void unknownPlayerIs404() throws Exception {
        admin(post("/api/admin/start"), null);

        admin(post("/api/admin/sales"), "{\"playerId\": \"nobody\", \"amount\": 5}").andExpect(status().isNotFound());
    }

    // AC-002-11
    @Test
    void playerAtZeroShowsOut() throws Exception {
        admin(post("/api/admin/start"), null);
        admin(post("/api/admin/sales"), "{\"playerId\": \"" + rob + "\", \"amount\": 80}");

        admin(get("/api/admin/game"), null).andExpect(jsonPath("$.players[0].out").value(true));
    }

    private ResultActions admin(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req, String body)
            throws Exception {
        req.header("X-Admin-Token", "secret-token");
        if (body != null) req.contentType(MediaType.APPLICATION_JSON).content(body);
        return mvc.perform(req);
    }
}

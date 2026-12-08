package com.xmasauction.controller;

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

// Spec: specs/001-setup-and-join.md
@SpringBootTest(properties = "admin.token=secret-token")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class AuctionApiTest {
    @Autowired
    MockMvc mvc;

    // AC-001-1
    @Test
    void adminSetsTheStartingBalance() throws Exception {
        setBalance("{\"startingBalance\": 100}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startingBalance").value(100))
                .andExpect(jsonPath("$.state").value("LOBBY"));
    }

    // AC-001-2
    @ParameterizedTest
    @ValueSource(strings = {"{\"startingBalance\": 0}", "{\"startingBalance\": -5}", "{\"startingBalance\": 5.5}",
            "{\"startingBalance\": \"100\"}", "{\"startingBalance\": null}", "{}", "not json"})
    void startingBalanceMustBeAWholeNumberOfAtLeastOne(String body) throws Exception {
        setBalance(body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").exists());
        mvc.perform(get("/api/game")).andExpect(jsonPath("$.startingBalance").doesNotExist());
    }

    // AC-001-3
    @Test
    void adminCallsNeedTheRightToken() throws Exception {
        mvc.perform(put("/api/admin/settings").contentType(MediaType.APPLICATION_JSON).content("{\"startingBalance\": 100}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/admin/settings").header("X-Admin-Token", "wrong")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"startingBalance\": 100}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/game")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/game")).andExpect(jsonPath("$.startingBalance").doesNotExist());
    }

    // AC-001-4
    @Test
    void adminGameListsPlayers() throws Exception {
        setBalance("{\"startingBalance\": 100}");
        join("{\"name\": \"Grandma\", \"pin\": \"4821\"}");

        mvc.perform(get("/api/admin/game").header("X-Admin-Token", "secret-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("LOBBY"))
                .andExpect(jsonPath("$.startingBalance").value(100))
                .andExpect(jsonPath("$.players[0].name").value("Grandma"))
                .andExpect(jsonPath("$.players[0].balance").value(100))
                .andExpect(jsonPath("$.players[0].out").value(false))
                .andExpect(jsonPath("$.players[0].id").isNotEmpty())
                .andExpect(jsonPath("$.players[0].pinHash").doesNotExist())
                .andExpect(jsonPath("$.players[0].sessionToken").doesNotExist());
    }

    // AC-001-5
    @Test
    void playerJoins() throws Exception {
        setBalance("{\"startingBalance\": 100}");

        join("{\"name\": \"Grandma\", \"pin\": \"4821\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.name").value("Grandma"))
                .andExpect(jsonPath("$.balance").value(100))
                .andExpect(jsonPath("$.sessionToken").isNotEmpty());
    }

    // AC-001-7
    @Test
    void pinSentAsANumberIsRejected() throws Exception {
        setBalance("{\"startingBalance\": 100}");

        join("{\"name\": \"Grandma\", \"pin\": 4821}").andExpect(status().isBadRequest());
    }

    // AC-001-9
    @Test
    void joiningBeforeTheBalanceIsSetIsClosed() throws Exception {
        join("{\"name\": \"Grandma\", \"pin\": \"4821\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Joining is closed"));
    }

    // AC-001-12
    @Test
    void publicGameShowsStateAndBalanceOnly() throws Exception {
        mvc.perform(get("/api/game"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("LOBBY"))
                .andExpect(jsonPath("$.startingBalance").isEmpty());

        setBalance("{\"startingBalance\": 100}");
        join("{\"name\": \"Grandma\", \"pin\": \"4821\"}");

        mvc.perform(get("/api/game"))
                .andExpect(jsonPath("$.startingBalance").value(100))
                .andExpect(jsonPath("$.players").doesNotExist());
    }

    private ResultActions setBalance(String body) throws Exception {
        return mvc.perform(put("/api/admin/settings").header("X-Admin-Token", "secret-token")
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions join(String body) throws Exception {
        return mvc.perform(post("/api/players").contentType(MediaType.APPLICATION_JSON).content(body));
    }
}

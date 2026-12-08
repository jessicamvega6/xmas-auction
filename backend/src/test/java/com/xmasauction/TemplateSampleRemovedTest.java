package com.xmasauction;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Spec: specs/000-remove-template-sample.md */
@SpringBootTest
@AutoConfigureMockMvc
class TemplateSampleRemovedTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext context;

    // AC-000-1
    @Test
    void sampleItemApiIsGone() throws Exception {
        mockMvc.perform(get("/api/items")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/items/1")).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/items").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"x\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/items/1")).andExpect(status().isNotFound());
    }

    // AC-000-2
    @Test
    void startsWithoutADatabase() {
        assertThat(context.getBeanNamesForType(DataSource.class)).isEmpty();
        assertThat(new ClassPathResource("data.sql").exists()).isFalse();
    }
}

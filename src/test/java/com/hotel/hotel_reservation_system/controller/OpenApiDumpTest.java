package com.hotel.hotel_reservation_system.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class OpenApiDumpTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void dumpOpenApiJson() throws Exception {
        byte[] body = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        Path out = Path.of("target/openapi.json");
        Files.createDirectories(out.getParent());
        Files.write(out, body);
        System.out.println("Wrote " + out.toAbsolutePath() + " (" + body.length + " bytes)");
    }
}

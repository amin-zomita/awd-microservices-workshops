package com.awd.candidat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// /api/candidates/instance doit renvoyer le port, et non être interprété comme /{id}
@SpringBootTest(properties = {"eureka.client.enabled=false", "server.port=8091"})
@AutoConfigureMockMvc
class InstanceControllerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void instanceRenvoieLePort() throws Exception {
        mvc.perform(get("/api/candidates/instance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("candidat"))
                .andExpect(jsonPath("$.port").value(8091));
    }
}

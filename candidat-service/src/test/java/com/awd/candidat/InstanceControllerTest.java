package com.awd.candidat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// /api/candidates/instance doit renvoyer le port, et non être interprété comme /{id}
@SpringBootTest(properties = {"eureka.client.enabled=false", "server.port=8091"})
class InstanceControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    // Workshop 6 : décodeur JWT simulé, aucun appel à Keycloak pendant les tests
    @MockitoBean
    private JwtDecoder jwtDecoder;

    /** Jeton user : /instance n'exige aucun rôle particulier, seulement d'être authentifié. */
    @BeforeEach
    void mockMvcWithToken() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .defaultRequest(get("/").with(SecurityTestSupport.user()))
                .build();
    }

    @Test
    void instanceRenvoieLePort() throws Exception {
        mvc.perform(get("/api/candidates/instance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("candidat"))
                .andExpect(jsonPath("$.port").value(8091));
    }
}

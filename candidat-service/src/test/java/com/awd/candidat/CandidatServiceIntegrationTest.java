package com.awd.candidat;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "eureka.client.enabled=false")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CandidatServiceIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    // Workshop 6 : décodeur JWT simulé, aucun appel à Keycloak pendant les tests
    @MockitoBean
    private JwtDecoder jwtDecoder;

    /** Toutes les requêtes portent un jeton admin : ces tests portent sur le métier, pas sur les rôles. */
    @BeforeEach
    void mockMvcWithToken() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .defaultRequest(get("/").with(SecurityTestSupport.admin()))
                .build();
    }

    @Autowired
    private ObjectMapper mapper;

    private long postAndGetId(String url, String body) throws Exception {
        String json = mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(json).get("id").asLong();
    }

    private long candidate(String email) throws Exception {
        return postAndGetId("/api/candidates", """
                {"firstname":"Badia","lastname":"Abouhdid","email":"%s",
                 "address":{"street":"Avenue Habib Bourguiba","houseNumber":"12","zipCode":"1001"}}
                """.formatted(email));
    }

    @Test
    void sampleDataIsLoaded() throws Exception {
        mvc.perform(get("/api/candidates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4));
    }

    @Test
    void createReadAndDeleteCandidate() throws Exception {
        long c = candidate("a@example.com");
        mvc.perform(get("/api/candidates/" + c))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.address.zipCode").value("1001"));

        mvc.perform(delete("/api/candidates/" + c)).andExpect(status().isNoContent());
        mvc.perform(get("/api/candidates/" + c)).andExpect(status().isNotFound());
    }

    @Test
    void duplicateEmailIsAConflict() throws Exception {
        mvc.perform(post("/api/candidates").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstname\":\"A\",\"lastname\":\"B\",\"email\":\"amine.bensalah@example.com\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void invalidEmailIsABadRequest() throws Exception {
        mvc.perform(post("/api/candidates").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstname\":\"A\",\"lastname\":\"B\",\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists());
    }

    @Test
    void swaggerDocsExposeOnlyCandidatEndpoints() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/candidates']").exists())
                .andExpect(jsonPath("$.paths['/api/addresses']").exists())
                .andExpect(jsonPath("$.paths['/api/jobs']").doesNotExist());
    }
}

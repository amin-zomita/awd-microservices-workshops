package com.awd.candidat;

import com.awd.candidat.client.JobClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static com.awd.candidat.SecurityTestSupport.admin;
import static com.awd.candidat.SecurityTestSupport.user;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Workshop 6 - partie A : règles d'accès de candidat-service (sans Keycloak : JwtDecoder simulé,
 * jetons factices fournis par {@code jwt()}).
 * <ul>
 *     <li>sans jeton : 401 ;</li>
 *     <li>rôle user : lecture (GET) autorisée, écriture refusée (403) ;</li>
 *     <li>rôle admin : lecture et écriture ;</li>
 *     <li>/actuator/** et Swagger : publics.</li>
 * </ul>
 */
@SpringBootTest(properties = "eureka.client.enabled=false")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CandidatSecurityTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private JobClient jobClient;

    private static final String NEW_CANDIDATE =
            "{\"firstname\":\"Test\",\"lastname\":\"Securite\",\"email\":\"test.securite@example.com\"}";

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void withoutTokenIs401() throws Exception {
        mvc.perform(get("/api/candidates"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
        mvc.perform(get("/api/addresses")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/candidates/instance")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/candidates").contentType(MediaType.APPLICATION_JSON).content(NEW_CANDIDATE))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void actuatorAndSwaggerArePublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/actuator/info")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
    }

    @Test
    void userCanRead() throws Exception {
        mvc.perform(get("/api/candidates").with(user()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4));
        mvc.perform(get("/api/candidates/1").with(user())).andExpect(status().isOk());
        mvc.perform(get("/api/addresses").with(user())).andExpect(status().isOk());
    }

    @Test
    void userCannotWrite() throws Exception {
        mvc.perform(post("/api/candidates").with(user())
                        .contentType(MediaType.APPLICATION_JSON).content(NEW_CANDIDATE))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/candidates/1").with(user())).andExpect(status().isForbidden());
        mvc.perform(put("/api/addresses/1").with(user())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"street\":\"Rue\",\"houseNumber\":\"1\",\"zipCode\":\"1000\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/candidates/1/favorite-jobs/1").with(user())).andExpect(status().isForbidden());

        // Rien n'a été modifié
        mvc.perform(get("/api/candidates").with(user())).andExpect(jsonPath("$.length()").value(4));
    }

    @Test
    void adminCanWrite() throws Exception {
        String location = mvc.perform(post("/api/candidates").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(NEW_CANDIDATE))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");

        mvc.perform(get(location).with(admin())).andExpect(status().isOk());
        mvc.perform(delete(location).with(admin())).andExpect(status().isNoContent());
    }

    @Test
    void tokenWithoutKnownRoleCanOnlyReachInstance() throws Exception {
        // Jeton valide mais sans rôle du client candidat-service (ex. un autre client du realm)
        mvc.perform(get("/api/candidates").with(jwt())).andExpect(status().isForbidden());
        mvc.perform(get("/api/candidates/instance").with(jwt())).andExpect(status().isOk());
    }
}

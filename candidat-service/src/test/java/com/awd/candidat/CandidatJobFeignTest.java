package com.awd.candidat;

import com.awd.candidat.client.JobClient;
import com.awd.candidat.dto.JobDTO;
import feign.FeignException;
import feign.Request;
import feign.RetryableException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.net.ConnectException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Workshop OpenFeign : le microservice job est remplacé par un mock du client Feign
 * ({@code @MockitoBean}). Eureka est désactivé : aucun service externe n'est nécessaire.
 */
@SpringBootTest(properties = "eureka.client.enabled=false")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CandidatJobFeignTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    // Workshop 6 : décodeur JWT simulé, aucun appel à Keycloak pendant les tests
    @MockitoBean
    private JwtDecoder jwtDecoder;

    /** Toutes les requêtes portent un jeton admin (lecture et écriture des favoris). */
    @BeforeEach
    void mockMvcWithToken() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .defaultRequest(get("/").with(SecurityTestSupport.admin()))
                .build();
    }

    @MockitoBean
    private JobClient jobClient;

    private static final JobDTO JAVA = new JobDTO(1L, "Java Spring Boot Developer", "Microservices", true, LocalDate.of(2026, 9, 28));
    private static final JobDTO WEB = new JobDTO(2L, "Web Developer", "Angular", false, LocalDate.of(2026, 9, 29));

    private static Request request(String url) {
        return Request.create(Request.HttpMethod.GET, url, Map.of(), null, StandardCharsets.UTF_8, null);
    }

    /** Ce que Feign lève quand le service job répond 404. */
    private static FeignException.NotFound notFound(long id) {
        return new FeignException.NotFound("404 Not Found", request("http://job/api/jobs/" + id), null, null);
    }

    /** Ce que Feign lève quand le service job est arrêté (connexion refusée). */
    private static RetryableException unreachable() {
        return new RetryableException(-1, "Connection refused", Request.HttpMethod.GET,
                new ConnectException("Connection refused"), (Long) null, request("http://job/api/jobs"));
    }

    @Test
    void listJobsFromJobService() throws Exception {
        when(jobClient.findAll()).thenReturn(List.of(JAVA, WEB));

        mvc.perform(get("/api/candidates/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Java Spring Boot Developer"))
                .andExpect(jsonPath("$[1].available").value(false));
    }

    @Test
    void getJobByIdFromJobService() throws Exception {
        when(jobClient.findById(1L)).thenReturn(JAVA);

        mvc.perform(get("/api/candidates/jobs/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownJobIsNotFound() throws Exception {
        when(jobClient.findById(9999L)).thenThrow(notFound(9999));

        mvc.perform(get("/api/candidates/jobs/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Job with id 9999 not found"));
    }

    @Test
    void saveAndListFavoriteJobs() throws Exception {
        when(jobClient.findById(1L)).thenReturn(JAVA);
        when(jobClient.findById(2L)).thenReturn(WEB);

        mvc.perform(post("/api/candidates/1/favorite-jobs/1"))
                .andExpect(status().isOk())
                .andExpect(content().string("Job saved as favorite successfully."));
        mvc.perform(post("/api/candidates/1/favorite-jobs/2")).andExpect(status().isOk());
        // Set : ajouter deux fois le même job ne crée pas de doublon
        mvc.perform(post("/api/candidates/1/favorite-jobs/2")).andExpect(status().isOk());

        mvc.perform(get("/api/candidates/1/favorite-jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // Les favoris sont propres à chaque candidat
        mvc.perform(get("/api/candidates/2/favorite-jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void favoriteWithUnknownJobIsNotFoundAndNotSaved() throws Exception {
        when(jobClient.findById(9999L)).thenThrow(notFound(9999));

        mvc.perform(post("/api/candidates/1/favorite-jobs/9999"))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Job not found with ID: 9999"));

        mvc.perform(get("/api/candidates/1/favorite-jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void favoriteForUnknownCandidateIsNotFound() throws Exception {
        when(jobClient.findById(1L)).thenReturn(JAVA);

        mvc.perform(post("/api/candidates/999/favorite-jobs/1")).andExpect(status().isNotFound());
        mvc.perform(get("/api/candidates/999/favorite-jobs")).andExpect(status().isNotFound());
    }

    @Test
    void favoriteDeletedInJobServiceIsSkipped() throws Exception {
        when(jobClient.findById(1L)).thenReturn(JAVA);
        when(jobClient.findById(2L)).thenReturn(WEB);
        mvc.perform(post("/api/candidates/1/favorite-jobs/1")).andExpect(status().isOk());
        mvc.perform(post("/api/candidates/1/favorite-jobs/2")).andExpect(status().isOk());

        // Le job 2 est ensuite supprimé dans le microservice job
        when(jobClient.findById(2L)).thenThrow(notFound(2));

        mvc.perform(get("/api/candidates/1/favorite-jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(1));
    }

    @Test
    void jobServiceUnreachableGives503() throws Exception {
        when(jobClient.findAll()).thenThrow(unreachable());
        when(jobClient.findById(anyLong())).thenThrow(unreachable());

        mvc.perform(get("/api/candidates/jobs"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("The job service is unavailable, please try again later"));
        mvc.perform(get("/api/candidates/jobs/1")).andExpect(status().isServiceUnavailable());
        mvc.perform(post("/api/candidates/1/favorite-jobs/1")).andExpect(status().isServiceUnavailable());
    }

    @Test
    void noJobInstanceInEurekaGives503() throws Exception {
        // Aucune instance "job" : le LoadBalancer renvoie 503, que Feign transforme en ServiceUnavailable
        when(jobClient.findAll()).thenThrow(new FeignException.ServiceUnavailable(
                "Load balancer does not contain an instance for the service job", request("http://job/api/jobs"), null, null));

        mvc.perform(get("/api/candidates/jobs")).andExpect(status().isServiceUnavailable());
        verify(jobClient, never()).findById(anyLong());
    }

    @Test
    void jobRejectingTheTokenIsNotA503() throws Exception {
        // Workshop 6 : un 401 / 403 du service appelé est relayé tel quel, ce n'est pas une panne
        when(jobClient.findAll()).thenThrow(new FeignException.Unauthorized(
                "401 Unauthorized", request("http://job/api/jobs"), null, null));
        when(jobClient.findById(1L)).thenThrow(new FeignException.Forbidden(
                "403 Forbidden", request("http://job/api/jobs/1"), null, null));

        mvc.perform(get("/api/candidates/jobs"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("The job service rejected the request: missing or invalid access token"));
        mvc.perform(get("/api/candidates/jobs/1")).andExpect(status().isForbidden());
    }
}

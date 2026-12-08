package com.awd.candidature;

import com.awd.candidature.client.CandidateClient;
import com.awd.candidature.client.JobClient;
import com.awd.candidature.dto.CandidateDTO;
import com.awd.candidature.dto.JobDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import feign.Request;
import feign.RetryableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.net.ConnectException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests sur H2 en mémoire (voir src/test/resources/application.properties) : ni MySQL ni Eureka nécessaires.
 * Les microservices candidat et job sont remplacés par des mocks des clients Feign ({@code @MockitoBean}).
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CandidatureServiceIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper mapper;

    @MockitoBean
    private CandidateClient candidateClient;

    @MockitoBean
    private JobClient jobClient;

    /** Par défaut, tout candidat et tout job existent et le job est disponible. */
    @BeforeEach
    void validCandidateAndJob() {
        when(candidateClient.findById(anyLong()))
                .thenAnswer(inv -> new CandidateDTO(inv.getArgument(0), "Amine", "Ben Salah", "amine@example.com"));
        when(jobClient.findById(anyLong()))
                .thenAnswer(inv -> new JobDTO(inv.getArgument(0), "Java Developer", true));
    }

    private static Request request(String url) {
        return Request.create(Request.HttpMethod.GET, url, Map.of(), null, StandardCharsets.UTF_8, null);
    }

    private static FeignException.NotFound notFound(String url) {
        return new FeignException.NotFound("404 Not Found", request(url), null, null);
    }

    private long postAndGetId(String url, String body) throws Exception {
        String json = mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(json).get("id").asLong();
    }

    private String application(long candidateId, long jobId) {
        return """
                {"candidateId":%d,"jobId":%d,"motivation":"Motivated","applicationDate":"2026-09-20"}
                """.formatted(candidateId, jobId);
    }

    @Test
    void createAndReadApplication() throws Exception {
        long id = postAndGetId("/api/applications", application(1, 2));

        mvc.perform(get("/api/applications/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidateId").value(1))
                .andExpect(jsonPath("$.jobId").value(2))
                .andExpect(jsonPath("$.motivation").value("Motivated"))
                .andExpect(jsonPath("$.applicationDate").value("2026-09-20"));
    }

    @Test
    void applicationDateDefaultsToToday() throws Exception {
        mvc.perform(post("/api/applications").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\":1,\"jobId\":1}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.applicationDate").value(LocalDate.now().toString()));
    }

    @Test
    void cannotApplyTwiceToSameJob() throws Exception {
        postAndGetId("/api/applications", application(1, 1));

        mvc.perform(post("/api/applications").contentType(MediaType.APPLICATION_JSON).content(application(1, 1)))
                .andExpect(status().isConflict());

        // Le même candidat peut toujours postuler à un autre job
        postAndGetId("/api/applications", application(1, 2));
    }

    @Test
    void unknownCandidateIsNotFound() throws Exception {
        when(candidateClient.findById(99L)).thenThrow(notFound("http://candidat/api/candidates/99"));

        mvc.perform(post("/api/applications").contentType(MediaType.APPLICATION_JSON).content(application(99, 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Candidate with id 99 not found"));
        mvc.perform(get("/api/applications")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void unknownJobIsNotFound() throws Exception {
        when(jobClient.findById(99L)).thenThrow(notFound("http://job/api/jobs/99"));

        mvc.perform(post("/api/applications").contentType(MediaType.APPLICATION_JSON).content(application(1, 99)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Job with id 99 not found"));
    }

    @Test
    void unavailableJobIsAConflict() throws Exception {
        when(jobClient.findById(3L)).thenReturn(new JobDTO(3L, "Closed job", false));

        mvc.perform(post("/api/applications").contentType(MediaType.APPLICATION_JSON).content(application(1, 3)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Job 3 is not available"));
        mvc.perform(get("/api/applications")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void unreachableServiceGives503() throws Exception {
        when(jobClient.findById(anyLong())).thenThrow(new RetryableException(-1, "Connection refused",
                Request.HttpMethod.GET, new ConnectException("Connection refused"), (Long) null,
                request("http://job/api/jobs/1")));

        mvc.perform(post("/api/applications").contentType(MediaType.APPLICATION_JSON).content(application(1, 1)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("The job service is unavailable, please try again later"));
    }

    @Test
    void filterByCandidateAndJob() throws Exception {
        postAndGetId("/api/applications", application(1, 1));
        postAndGetId("/api/applications", application(1, 2));
        postAndGetId("/api/applications", application(2, 1));

        mvc.perform(get("/api/applications")).andExpect(jsonPath("$.length()").value(3));
        mvc.perform(get("/api/applications?candidateId=1")).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/applications?jobId=1")).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/applications?candidateId=2&jobId=1")).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void updateAndDeleteApplication() throws Exception {
        long id = postAndGetId("/api/applications", application(1, 1));

        mvc.perform(put("/api/applications/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivation\":\"New text\",\"applicationDate\":\"2026-09-21\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.motivation").value("New text"))
                .andExpect(jsonPath("$.applicationDate").value("2026-09-21"));

        mvc.perform(delete("/api/applications/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/applications/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void emptyBodyIsRejected() throws Exception {
        mvc.perform(post("/api/applications").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.candidateId").exists())
                .andExpect(jsonPath("$.errors.jobId").exists());
    }

    @Test
    void remote401IsRelayedNot503() throws Exception {
        // Workshop 6 : candidat-service refuse l'appel (pas de jeton relayé) → 401, pas 503
        when(candidateClient.findById(anyLong())).thenThrow(new FeignException.Unauthorized(
                "401 Unauthorized", request("http://candidat/api/candidates/1"), null, null));

        mvc.perform(post("/api/applications").contentType(MediaType.APPLICATION_JSON).content(application(1, 1)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail")
                        .value("The candidat service rejected the request: missing or invalid access token"));
        mvc.perform(get("/api/applications")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void remote403IsRelayedNot503() throws Exception {
        when(jobClient.findById(anyLong())).thenThrow(new FeignException.Forbidden(
                "403 Forbidden", request("http://job/api/jobs/1"), null, null));

        mvc.perform(post("/api/applications").contentType(MediaType.APPLICATION_JSON).content(application(1, 1)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("The job service denied access: insufficient role"));
    }
}

package com.awd.candidature;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Tests sur H2 en mémoire (voir src/test/resources/application.properties) : ni MySQL ni Eureka nécessaires. */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CandidatureServiceIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper mapper;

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
}

package com.awd.job;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class JobServiceIntegrationTest {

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

    private long category(String name) throws Exception {
        return postAndGetId("/api/categories", "{\"name\":\"" + name + "\"}");
    }

    private long job(String name, boolean available, long categoryId) throws Exception {
        return postAndGetId("/api/jobs", """
                {"name":"%s","description":"d","available":%s,"date":"2026-09-01","categoryId":%d}
                """.formatted(name, available, categoryId));
    }

    @Test
    void createReadAndDeleteJob() throws Exception {
        long cat = category("Software Development");
        long j = job("Java Dev", true, cat);
        mvc.perform(get("/api/jobs/" + j))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.category.name").value("Software Development"));

        mvc.perform(delete("/api/jobs/" + j)).andExpect(status().isNoContent());
        mvc.perform(get("/api/jobs/" + j)).andExpect(status().isNotFound());
    }

    @Test
    void filterJobsByAvailabilityAndCategory() throws Exception {
        long cat1 = category("Dev");
        long cat2 = category("Data");
        job("Java Dev", true, cat1);
        job("Angular Dev", false, cat1);
        job("Data Analyst", true, cat2);

        mvc.perform(get("/api/jobs")).andExpect(jsonPath("$.length()").value(3));
        mvc.perform(get("/api/jobs?available=true")).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/jobs?categoryId=" + cat1)).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/categories/" + cat2 + "/jobs")).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void categoryWithJobsCannotBeDeleted() throws Exception {
        long cat = category("Dev");
        job("Java Dev", true, cat);
        mvc.perform(delete("/api/categories/" + cat)).andExpect(status().isConflict());
    }

    @Test
    void unknownJobIsNotFound() throws Exception {
        mvc.perform(get("/api/jobs/999")).andExpect(status().isNotFound());
    }

    @Test
    void swaggerDocsExposeOnlyJobEndpoints() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/jobs']").exists())
                .andExpect(jsonPath("$.paths['/api/categories']").exists())
                .andExpect(jsonPath("$.paths['/api/candidates']").doesNotExist());
    }
}

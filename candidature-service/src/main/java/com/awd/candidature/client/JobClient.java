package com.awd.candidature.client;

import com.awd.candidature.dto.JobDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Client Feign du microservice job. {@code name = "job"} sans url :
 * instance trouvée dans Eureka et choisie par Spring Cloud LoadBalancer.
 */
@FeignClient(name = "job")
public interface JobClient {

    // Lève FeignException.NotFound si le job n'existe pas
    @GetMapping("/api/jobs/{id}")
    JobDTO findById(@PathVariable("id") Long id);
}

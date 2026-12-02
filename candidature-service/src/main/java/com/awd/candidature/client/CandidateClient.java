package com.awd.candidature.client;

import com.awd.candidature.dto.CandidateDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Client Feign du microservice candidat. {@code name = "candidat"} sans url :
 * instance trouvée dans Eureka et choisie par Spring Cloud LoadBalancer.
 */
@FeignClient(name = "candidat")
public interface CandidateClient {

    // Lève FeignException.NotFound si le candidat n'existe pas
    @GetMapping("/api/candidates/{id}")
    CandidateDTO findById(@PathVariable("id") Long id);
}

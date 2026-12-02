package com.awd.candidat.client;

import com.awd.candidat.dto.JobDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

/**
 * Client Feign du microservice job : chaque méthode devient un appel HTTP synchrone.
 * <p>
 * {@code name = "job"} sans {@code url} : "job" est le nom Eureka du service
 * (spring.application.name). Feign demande ses instances à Eureka et Spring Cloud
 * LoadBalancer en choisit une à chaque appel. On ne fige aucun port : une 2e instance
 * de job (8092) est utilisée automatiquement. L'énoncé (url = "http://localhost:8082")
 * cite cette option comme l'évolution avec Eureka.
 */
@FeignClient(name = "job")
public interface JobClient {

    // Même chemin que JobController.findAll() du microservice job
    @GetMapping("/api/jobs")
    List<JobDTO> findAll();

    // Lève FeignException.NotFound si le job n'existe pas (réponse 404 du service job)
    @GetMapping("/api/jobs/{id}")
    JobDTO findById(@PathVariable("id") Long id);
}

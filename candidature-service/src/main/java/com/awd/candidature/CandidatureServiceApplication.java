package com.awd.candidature;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Microservice CANDIDATURE : candidatures (candidateId, jobId), base MySQL awd_candidature_db (port 8085).
 */
@SpringBootApplication
@EnableDiscoveryClient
public class CandidatureServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CandidatureServiceApplication.class, args);
    }
}

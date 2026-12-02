package com.awd.candidature;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * Microservice CANDIDATURE : candidatures (candidateId, jobId), base MySQL awd_candidature_db (port 8085).
 * {@code @EnableFeignClients} : Spring scanne le package et crée une implémentation
 * pour chaque interface annotée {@code @FeignClient} (appels REST synchrones).
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients
public class CandidatureServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CandidatureServiceApplication.class, args);
    }
}

package com.awd.candidat;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * Microservice CANDIDAT : candidats et adresses, base H2 en mémoire (port 8081).
 * {@code @EnableFeignClients} : Spring scanne le package et crée une implémentation
 * pour chaque interface annotée {@code @FeignClient} (appels REST synchrones).
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients
public class CandidatServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CandidatServiceApplication.class, args);
    }
}

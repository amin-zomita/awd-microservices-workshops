package com.awd.candidat;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Microservice CANDIDAT : candidats et adresses, base H2 en mémoire (port 8081).
 */
@SpringBootApplication
@EnableDiscoveryClient
public class CandidatServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CandidatServiceApplication.class, args);
    }
}

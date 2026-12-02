package com.awd.job;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Microservice JOB : offres d'emploi et catégories, base MySQL awd_job_db (port 8082).
 */
@SpringBootApplication
@EnableDiscoveryClient
public class JobServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(JobServiceApplication.class, args);
    }
}

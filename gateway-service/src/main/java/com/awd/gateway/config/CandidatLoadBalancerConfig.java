package com.awd.gateway.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.context.annotation.Configuration;

/**
 * Applique l'algorithme Random UNIQUEMENT au service "candidat".
 * Les autres services (job, candidature...) gardent le Round Robin par défaut.
 * <p>
 * Activable sans toucher au code : app.lb.candidat-random=true
 * (défaut false = Round Robin pour candidat aussi), par exemple :
 * mvnw spring-boot:run "-Dspring-boot.run.arguments=--app.lb.candidat-random=true"
 */
@Configuration
@ConditionalOnProperty(name = "app.lb.candidat-random", havingValue = "true")
@LoadBalancerClient(name = "candidat", configuration = RandomLoadBalancerConfig.class)
public class CandidatLoadBalancerConfig {
}

package com.awd.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Configuration DYNAMIQUE - méthode 1 (classe Java), active avec le profil "java-routes".
 * <p>
 * Dynamique : l'URI "lb://nom" ne contient ni hôte ni port ; la Gateway demande à Eureka
 * les instances du service, puis Spring Cloud LoadBalancer en choisit une à chaque requête.
 * (Statique serait .uri("http://localhost:8081") : adresse figée, sans Eureka ni répartition.)
 * <p>
 * Avec ce profil, le profil "default" n'est plus actif : les routes de
 * application-default.properties ne sont pas chargées, il n'y a donc aucun doublon.
 */
@Configuration
@Profile("java-routes")
public class GatewayRoutesConfig {

    @Bean
    public RouteLocator gatewayRoutes(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("candidat", r -> r.path("/api/candidates/**", "/api/addresses/**")
                        .uri("lb://candidat"))
                .route("job", r -> r.path("/api/jobs/**", "/api/categories/**")
                        .uri("lb://job"))
                .route("candidature", r -> r.path("/api/applications/**")
                        .uri("lb://candidature"))
                .route("meeting", r -> r.path("/api/meetings/**")
                        .uri("lb://meeting"))
                .route("notification", r -> r.path("/api/notifications/**")
                        .uri("lb://notification"))
                .build();
    }
}

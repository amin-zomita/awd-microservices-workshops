package com.awd.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

/**
 * Workshop 6 - partie B : la Gateway refuse toute requête sans jeton Keycloak valide (401).
 * <p>
 * La Gateway est réactive (WebFlux/Netty) : on configure un {@link SecurityWebFilterChain}
 * (et non le SecurityFilterChain Servlet). Elle vérifie seulement l'authentification ; les
 * autorisations par rôle restent dans les services (candidat-service : user / admin).
 * L'en-tête Authorization n'est pas retiré par la Gateway : il est relayé aux services.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(exchange -> exchange
                        // Comme l'énoncé : /eureka/** public ; Actuator public pour la supervision
                        .pathMatchers("/eureka/**", "/actuator/**").permitAll()
                        .anyExchange().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> { }))
                .build();
    }
}

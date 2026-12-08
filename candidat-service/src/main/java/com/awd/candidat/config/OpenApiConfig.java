package com.awd.candidat.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    /** Nom du schéma de sécurité : bouton "Authorize" de Swagger UI (jeton Keycloak à coller). */
    private static final String BEARER = "bearerAuth";

    @Bean
    public OpenAPI awdOpenApi(@Value("${server.port:8081}") String port) {
        return new OpenAPI()
                .info(new Info()
                        .title("AWD - Microservice Candidat")
                        .version("1.0.0")
                        .description("Gestion des candidats et de leurs adresses. Base H2 en mémoire. "
                                + "Sécurisé par Keycloak (Workshop 6) : coller un access token via Authorize.")
                        .contact(new Contact().name("Badia Abouhdid")))
                .servers(List.of(new Server().url("http://localhost:" + port).description("Local")))
                // Workshop 6 : jeton JWT envoyé dans l'en-tête Authorization: Bearer <jeton>
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                        .description("Access token Keycloak (realm JobBoardKeycloack)")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}

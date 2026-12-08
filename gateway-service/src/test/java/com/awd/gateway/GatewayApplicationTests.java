package com.awd.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * Le contexte démarre (routes du profil par défaut) sans Eureka ni Keycloak : le décodeur
 * de jetons est simulé. Workshop 6 : sans jeton, la Gateway répond 401 ; Actuator est public.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "eureka.client.enabled=false")
@AutoConfigureWebTestClient
class GatewayApplicationTests {

    @Autowired
    private WebTestClient client;

    @MockitoBean
    private ReactiveJwtDecoder jwtDecoder;

    @Test
    void contextLoads() {
    }

    @Test
    void routeWithoutTokenIs401() {
        client.get().uri("/api/candidates").exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().valueEquals("WWW-Authenticate", "Bearer");
        client.get().uri("/api/jobs").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void actuatorHealthIsPublic() {
        // Sans Eureka, le statut peut être UP ou DOWN : seule compte l'absence de 401
        client.get().uri("/actuator/health").exchange()
                .expectStatus().value(status -> org.assertj.core.api.Assertions.assertThat(status).isNotEqualTo(401));
        client.get().uri("/actuator/info").exchange().expectStatus().isOk();
    }
}

package com.awd.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// Vérifie que le contexte démarre (routes du profil par défaut), sans serveur Eureka
@SpringBootTest(properties = "eureka.client.enabled=false")
class GatewayApplicationTests {

    @Test
    void contextLoads() {
    }
}

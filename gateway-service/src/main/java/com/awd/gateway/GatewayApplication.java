package com.awd.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * API Gateway (port 8090) : point d'entrée unique vers les microservices.
 * <p>
 * {@code @EnableDiscoveryClient} remplace {@code @EnableEurekaClient} de l'énoncé
 * (annotation supprimée de Spring Cloud). Les routes sont définies selon le profil :
 * <ul>
 *     <li>aucun profil : application-default.properties (dynamique, lb://, méthode 2) ;</li>
 *     <li>static : application-static.properties (statique, http://localhost:PORT) ;</li>
 *     <li>java-routes : {@link com.awd.gateway.config.GatewayRoutesConfig} (dynamique, méthode 1).</li>
 * </ul>
 */
@SpringBootApplication
@EnableDiscoveryClient
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}

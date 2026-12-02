package com.awd.gateway.config;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.loadbalancer.core.RandomLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ReactorLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/**
 * Algorithme Random pour Spring Cloud LoadBalancer.
 * <p>
 * Volontairement SANS {@code @Configuration} : sinon le component scan l'enregistrerait
 * dans le contexte principal et Random s'appliquerait à TOUS les services. Ici, elle
 * n'est chargée que dans le contexte LoadBalancer du service "candidat", via
 * {@link CandidatLoadBalancerConfig} ({@code @LoadBalancerClient}).
 */
public class RandomLoadBalancerConfig {

    @Bean
    public ReactorLoadBalancer<ServiceInstance> randomLoadBalancer(Environment environment,
                                                                   LoadBalancerClientFactory factory) {
        // Nom du service pour lequel ce contexte LoadBalancer a été créé ("candidat")
        String name = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
        return new RandomLoadBalancer(factory.getLazyProvider(name, ServiceInstanceListSupplier.class), name);
    }
}

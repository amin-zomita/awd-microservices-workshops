package com.awd.candidat.config;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Workshop 6 : propagation du jeton. Chaque appel Feign sortant (ici vers job) reçoit l'en-tête
 * {@code Authorization} de la requête HTTP en cours de traitement.
 * <p>
 * Hors requête HTTP (thread du listener RabbitMQ, test unitaire...), RequestContextHolder ne
 * contient rien : l'intercepteur ne fait alors rien. Le jeton n'est jamais journalisé.
 */
@Component
public class FeignAuthInterceptor implements RequestInterceptor {

    @Override
    public void apply(RequestTemplate template) {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            HttpServletRequest request = attributes.getRequest();
            String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
            if (authorization != null && !authorization.isBlank()) {
                template.header(HttpHeaders.AUTHORIZATION, authorization);
            }
        }
    }
}

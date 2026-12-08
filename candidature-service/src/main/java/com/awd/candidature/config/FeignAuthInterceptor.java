package com.awd.candidature.config;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Workshop 6 : propagation du jeton. Chaque appel Feign sortant (vers candidat et job) reçoit
 * l'en-tête {@code Authorization} de la requête HTTP en cours de traitement : candidat-service,
 * qui exige un jeton, voit ainsi l'utilisateur d'origine (et ses rôles).
 * <p>
 * Sans requête HTTP courante (test unitaire, thread d'arrière-plan), RequestContextHolder ne
 * contient rien : l'intercepteur ne fait rien. Le jeton n'est jamais journalisé.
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

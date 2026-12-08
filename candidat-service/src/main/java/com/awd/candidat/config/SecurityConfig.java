package com.awd.candidat.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.security.servlet.PathRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * Workshop 6 - partie A : candidat-service est un resource server OAuth2.
 * <p>
 * Chaque requête doit porter un jeton {@code Authorization: Bearer <JWT>} émis par Keycloak
 * (realm JobBoardKeycloack). La signature est vérifiée localement avec les clés publiques
 * du realm (JWKS, mises en cache), puis l'émetteur ({@code iss}) et l'expiration ({@code exp}).
 * Sans jeton ou avec un jeton invalide : 401. Jeton valide mais rôle insuffisant : 403
 * ({@code @PreAuthorize} sur les contrôleurs, activé par {@link EnableMethodSecurity}).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   JwtAuthenticationConverter jwtAuthenticationConverter) throws Exception {
        http
                // API REST sans état appelée avec un jeton : pas de cookie de session, donc pas de CSRF
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Supervision (Eureka lit /actuator/health) et documentation : publics
                        .requestMatchers(path("/actuator/**"),
                                path("/swagger-ui/**"), path("/swagger-ui.html"), path("/v3/api-docs/**"))
                        .permitAll()
                        // Console H2 (outil de développement, base en mémoire)
                        .requestMatchers(PathRequest.toH2Console()).permitAll()
                        .anyRequest().authenticated())
                // La console H2 s'affiche dans des frames de la même origine
                .headers(h -> h.frameOptions(f -> f.sameOrigin()))
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)));
        return http.build();
    }

    /** Rôles Keycloak (resource_access / realm_access) → autorités ROLE_xxx. */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter(
            @Value("${app.security.keycloak-client-id:candidat-service}") String clientId) {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new KeycloakRoleConverter(clientId));
        return converter;
    }

    /**
     * Motif de chemin explicite : la console H2 enregistre une 2e servlet, et un simple
     * requestMatchers("/...") ne saurait plus à quelle servlet appliquer le motif.
     */
    private static RequestMatcher path(String pattern) {
        return PathPatternRequestMatcher.withDefaults().matcher(pattern);
    }
}

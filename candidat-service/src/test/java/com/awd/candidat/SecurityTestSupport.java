package com.awd.candidat;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

/**
 * Jetons factices pour MockMvc (Workshop 6). {@code jwt()} place directement une authentification
 * JWT dans le contexte de sécurité : ni Keycloak ni signature ne sont nécessaires. Les autorités
 * sont celles que produirait {@link com.awd.candidat.config.KeycloakRoleConverter}.
 */
final class SecurityTestSupport {

    private SecurityTestSupport() {
    }

    /** Utilisateur avec le rôle client candidat-service/user (ex. amine) : lecture seule. */
    static RequestPostProcessor user() {
        return jwt().jwt(j -> j.claim("preferred_username", "amine"))
                .authorities(new SimpleGrantedAuthority("ROLE_user"));
    }

    /** Utilisateur avec les rôles user et admin (ex. ahmed) : lecture et écriture. */
    static RequestPostProcessor admin() {
        return jwt().jwt(j -> j.claim("preferred_username", "ahmed"))
                .authorities(new SimpleGrantedAuthority("ROLE_user"), new SimpleGrantedAuthority("ROLE_admin"));
    }
}

package com.awd.candidat;

import com.awd.candidat.config.KeycloakRoleConverter;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Test unitaire du convertisseur de rôles Keycloak, sur un jeton factice (sans Spring ni Keycloak). */
class KeycloakRoleConverterTest {

    private final KeycloakRoleConverter converter = new KeycloakRoleConverter("candidat-service");

    private static Jwt.Builder token() {
        return Jwt.withTokenValue("factice")
                .header("alg", "RS256")
                .issuer("http://localhost:8089/realms/JobBoardKeycloack")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .subject("ahmed");
    }

    private List<String> authorities(Jwt jwt) {
        return converter.convert(jwt).stream().map(GrantedAuthority::getAuthority).toList();
    }

    @Test
    void clientRolesBecomeSpringRoles() {
        Jwt jwt = token()
                .claim("scope", "openid profile email")
                .claim("resource_access", Map.of(
                        "candidat-service", Map.of("roles", List.of("user", "admin")),
                        "account", Map.of("roles", List.of("manage-account"))))
                .claim("realm_access", Map.of("roles", List.of("offline_access")))
                .build();

        assertThat(authorities(jwt))
                .contains("ROLE_user", "ROLE_admin", "ROLE_offline_access", "SCOPE_openid", "SCOPE_profile")
                // Les rôles d'un autre client ne sont pas pris en compte
                .doesNotContain("ROLE_manage-account");
    }

    @Test
    void tokenWithoutRolesGivesOnlyScopes() {
        Jwt jwt = token().claim("scope", "email").build();

        assertThat(authorities(jwt)).containsExactly("SCOPE_email");
    }

    @Test
    void otherClientOnlyGivesNoCandidatRole() {
        Jwt jwt = token()
                .claim("resource_access", Map.of("gateway", Map.of("roles", List.of("admin"))))
                .build();

        assertThat(authorities(jwt)).isEmpty();
    }
}

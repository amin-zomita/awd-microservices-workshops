package com.awd.candidat.config;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Transforme les rôles Keycloak d'un jeton JWT en autorités Spring Security.
 * <p>
 * Par défaut, Spring ne lit que le claim {@code scope} et produit des autorités {@code SCOPE_xxx} :
 * les rôles Keycloak seraient ignorés et {@code hasRole('admin')} échouerait toujours (403).
 * Keycloak range les rôles dans :
 * <ul>
 *     <li>{@code resource_access.<client>.roles} : rôles du client (ici candidat-service : user, admin) ;</li>
 *     <li>{@code realm_access.roles} : rôles du realm (lus en complément).</li>
 * </ul>
 * Chaque rôle devient {@code ROLE_<rôle>} (ex. {@code ROLE_admin}), ce qu'attend {@code hasRole('admin')}.
 * Les autorités {@code SCOPE_xxx} par défaut sont conservées.
 */
public class KeycloakRoleConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    private final String clientId;
    private final JwtGrantedAuthoritiesConverter scopes = new JwtGrantedAuthoritiesConverter();

    public KeycloakRoleConverter(String clientId) {
        this.clientId = clientId;
    }

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        Set<GrantedAuthority> authorities = new LinkedHashSet<>(scopes.convert(jwt));

        Map<String, Object> resourceAccess = jwt.getClaimAsMap("resource_access");
        if (resourceAccess != null && resourceAccess.get(clientId) instanceof Map<?, ?> client) {
            addRoles(client.get("roles"), authorities);
        }

        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess != null) {
            addRoles(realmAccess.get("roles"), authorities);
        }
        return new ArrayList<>(authorities);
    }

    private static void addRoles(Object roles, Set<GrantedAuthority> authorities) {
        if (roles instanceof List<?> list) {
            for (Object role : list) {
                authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
            }
        }
    }
}

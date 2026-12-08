package com.awd.candidat.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Endpoint technique (atelier API Gateway) : indique quelle instance a répondu.
 * <p>
 * Pas de conflit avec GET /api/candidates/{id} : Spring MVC privilégie toujours
 * le chemin littéral "/instance" au chemin à variable "/{id}".
 * Placé hors de CandidateController pour ne pas toucher à la logique métier.
 * <p>
 * Workshop 6 : pas de {@code @PreAuthorize}, tout jeton valide suffit (SecurityConfig :
 * anyRequest().authenticated()), quel que soit le rôle (y compris un compte de service).
 */
@RestController
@Tag(name = "Instance")
public class InstanceController {

    // Port réel de cette instance (8081, ou 8091 avec --server.port=8091)
    @Value("${server.port}")
    private String port;

    @Operation(summary = "Port de l'instance qui répond (test du load balancing)")
    @GetMapping("/api/candidates/instance")
    public Map<String, Object> instance() {
        return Map.of("service", "candidat", "port", Integer.parseInt(port));
    }
}

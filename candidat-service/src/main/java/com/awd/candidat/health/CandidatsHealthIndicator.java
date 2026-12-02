package com.awd.candidat.health;

import com.awd.candidat.repository.CandidateRepository;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Indicateur de santé personnalisé pour le microservice candidat.
 * <p>
 * Spring Boot dérive le nom du composant du nom de la classe sans le suffixe
 * "HealthIndicator" : il apparaît donc dans /actuator/health sous "candidats".
 * <ul>
 *     <li>UP : la base répond, avec le détail "candidats" = nombre de candidats ;</li>
 *     <li>DOWN : la requête échoue, avec le message d'erreur en détail.</li>
 * </ul>
 */
@Component
public class CandidatsHealthIndicator implements HealthIndicator {

    private final CandidateRepository candidateRepository;

    public CandidatsHealthIndicator(CandidateRepository candidateRepository) {
        this.candidateRepository = candidateRepository;
    }

    @Override
    public Health health() {
        try {
            // Requête simple (SELECT COUNT) : prouve que la base répond réellement
            long nombre = candidateRepository.count();
            return Health.up()
                    .withDetail("candidats", nombre)
                    .build();
        } catch (Exception e) {
            // Base injoignable ou erreur SQL : le service est déclaré DOWN
            return Health.down()
                    .withDetail("erreur", e.getMessage())
                    .build();
        }
    }
}

package com.awd.candidat.exception;

import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Erreurs des appels Feign vers le microservice job (sans Resilience4j).
 * <p>
 * Les 404 de job sont traités dans le contrôleur. Toute autre {@link FeignException}
 * devient une réponse 503 claire au lieu d'une erreur 500 :
 * <ul>
 *     <li>job arrêté ou injoignable : {@code RetryableException} (connexion refusée, timeout) ;</li>
 *     <li>aucune instance dans Eureka : le LoadBalancer renvoie 503 ({@code FeignException.ServiceUnavailable}) ;</li>
 *     <li>erreur 5xx renvoyée par job.</li>
 * </ul>
 */
@RestControllerAdvice
public class RemoteServiceExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(RemoteServiceExceptionHandler.class);

    @ExceptionHandler(FeignException.class)
    public ProblemDetail handleFeign(FeignException ex) {
        log.warn("Appel au microservice job en échec (status {}) : {}", ex.status(), ex.getMessage());
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "The job service is unavailable, please try again later");
        pd.setTitle("Service unavailable");
        return pd;
    }
}

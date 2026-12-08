package com.awd.candidature.exception;

import org.springframework.http.HttpStatus;

/**
 * Workshop 6 : le microservice appelé (candidat ou job) a refusé la requête : jeton absent ou
 * invalide (401) ou rôle insuffisant (403). Ce statut est renvoyé tel quel à l'appelant :
 * ce n'est pas une panne, donc pas un 503.
 */
public class RemoteAccessDeniedException extends RuntimeException {

    private final HttpStatus status;

    public RemoteAccessDeniedException(String service, HttpStatus status, Throwable cause) {
        super(status == HttpStatus.UNAUTHORIZED
                ? "The " + service + " service rejected the request: missing or invalid access token"
                : "The " + service + " service denied access: insufficient role", cause);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}

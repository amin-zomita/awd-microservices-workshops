package com.awd.candidature.exception;

/** Un microservice appelé (candidat ou job) est arrêté, injoignable ou en erreur : réponse 503. */
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String service, Throwable cause) {
        super("The " + service + " service is unavailable, please try again later", cause);
    }
}

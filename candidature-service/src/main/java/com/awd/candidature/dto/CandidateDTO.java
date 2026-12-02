package com.awd.candidature.dto;

/**
 * Candidat lu dans le microservice candidat (champs utiles uniquement, non persisté).
 * Les autres champs JSON (adresse...) sont ignorés par Jackson.
 */
public record CandidateDTO(Long id, String firstname, String lastname, String email) {
}

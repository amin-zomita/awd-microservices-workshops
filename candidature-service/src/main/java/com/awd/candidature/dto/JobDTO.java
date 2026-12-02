package com.awd.candidature.dto;

/**
 * Job lu dans le microservice job (champs utiles uniquement, non persisté).
 * {@code available} sert à refuser une candidature sur un job fermé (409).
 */
public record JobDTO(Long id, String name, boolean available) {
}

package com.awd.candidat.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

/**
 * Job reçu du microservice job (copie des champs simples de son JobResponse).
 * <p>
 * Simple objet de transfert : il n'est pas persisté dans la base du candidat et il n'y a
 * aucun repository Job ici. La catégorie (objet imbriqué) n'est pas reprise ; les champs
 * JSON inconnus sont ignorés par Jackson.
 */
@Schema(description = "Job read from the job microservice")
public record JobDTO(

        @Schema(example = "1")
        Long id,

        @Schema(example = "Java Spring Boot Developer")
        String name,

        @Schema(example = "Build microservices with Spring Boot")
        String description,

        @Schema(example = "true")
        boolean available,

        @Schema(example = "2026-09-28", type = "string", format = "date")
        LocalDate date
) {
}

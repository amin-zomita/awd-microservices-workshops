package com.awd.candidature.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

@Schema(description = "Candidature returned by the API. The candidate and the job are referenced by id.")
public record ApplicationResponse(

        @Schema(example = "1")
        Long id,

        @Schema(example = "2026-09-29", type = "string", format = "date")
        LocalDate applicationDate,

        @Schema(example = "I have 2 years of experience with Spring Boot microservices.")
        String motivation,

        @Schema(description = "Id of the candidate (candidat service)", example = "1")
        Long candidateId,

        @Schema(description = "Id of the job (job service)", example = "1")
        Long jobId
) {
}

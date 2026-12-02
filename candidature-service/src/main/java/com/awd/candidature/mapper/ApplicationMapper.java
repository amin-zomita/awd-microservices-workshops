package com.awd.candidature.mapper;

import com.awd.candidature.dto.ApplicationResponse;
import com.awd.candidature.entity.Application;

/** Converts Application entities to DTOs. */
public final class ApplicationMapper {

    private ApplicationMapper() {
    }

    public static ApplicationResponse toResponse(Application application) {
        return new ApplicationResponse(
                application.getId(),
                application.getApplicationDate(),
                application.getMotivation(),
                application.getCandidateId(),
                application.getJobId());
    }
}

package com.awd.candidature.service;

import com.awd.candidature.dto.ApplicationRequest;
import com.awd.candidature.dto.ApplicationResponse;
import com.awd.candidature.dto.ApplicationUpdateRequest;
import com.awd.candidature.entity.Application;
import com.awd.candidature.exception.ConflictException;
import com.awd.candidature.exception.ResourceNotFoundException;
import com.awd.candidature.mapper.ApplicationMapper;
import com.awd.candidature.repository.ApplicationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Candidature business logic.
 * <p>
 * Microservice : ce service ne travaille que sur sa propre base (les candidatures). Le candidat et le job
 * appartiennent aux microservices candidat et job : il n'y a plus de transaction partagée avec ces domaines,
 * {@code @Transactional} ne couvre que la base des candidatures. Les lectures du candidat et du job
 * deviendront des appels HTTP (OpenFeign + Eureka).
 */
@Service
@Transactional
public class ApplicationService {

    private final ApplicationRepository applicationRepository;

    public ApplicationService(ApplicationRepository applicationRepository) {
        this.applicationRepository = applicationRepository;
    }

    /** Lists candidatures, optionally filtered by candidate and/or job. */
    @Transactional(readOnly = true)
    public List<ApplicationResponse> search(Long candidateId, Long jobId) {
        return applicationRepository.search(candidateId, jobId).stream()
                .map(ApplicationMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ApplicationResponse findById(Long id) {
        return ApplicationMapper.toResponse(getApplication(id));
    }

    /**
     * Business rules:
     * - a candidate cannot apply twice to the same job (409)
     */
    public ApplicationResponse create(ApplicationRequest request) {
        // À compléter à la séance OpenFeign : vérifier que le candidat et le job existent (404)
        // et que le job est disponible (409) en appelant les microservices candidat et job via Eureka.

        if (applicationRepository.existsByCandidateIdAndJobId(request.candidateId(), request.jobId())) {
            throw new ConflictException("Candidate " + request.candidateId() + " already applied to job " + request.jobId());
        }

        Application application = new Application();
        application.setCandidateId(request.candidateId());
        application.setJobId(request.jobId());
        application.setMotivation(request.motivation());
        application.setApplicationDate(request.applicationDate() != null ? request.applicationDate() : LocalDate.now());
        return ApplicationMapper.toResponse(applicationRepository.save(application));
    }

    public ApplicationResponse update(Long id, ApplicationUpdateRequest request) {
        Application application = getApplication(id);
        application.setMotivation(request.motivation());
        application.setApplicationDate(request.applicationDate());
        return ApplicationMapper.toResponse(application);
    }

    public void delete(Long id) {
        applicationRepository.delete(getApplication(id));
    }

    private Application getApplication(Long id) {
        return applicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application", id));
    }
}

package com.awd.candidature.service;

import com.awd.candidature.client.CandidateClient;
import com.awd.candidature.client.JobClient;
import com.awd.candidature.dto.ApplicationRequest;
import com.awd.candidature.dto.ApplicationResponse;
import com.awd.candidature.dto.ApplicationUpdateRequest;
import com.awd.candidature.dto.JobDTO;
import com.awd.candidature.entity.Application;
import com.awd.candidature.exception.ConflictException;
import com.awd.candidature.exception.RemoteAccessDeniedException;
import com.awd.candidature.exception.ResourceNotFoundException;
import com.awd.candidature.exception.ServiceUnavailableException;
import com.awd.candidature.mapper.ApplicationMapper;
import com.awd.candidature.repository.ApplicationRepository;
import feign.FeignException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Candidature business logic.
 * <p>
 * Microservice : ce service ne travaille que sur sa propre base (les candidatures). Le candidat et le job
 * appartiennent aux microservices candidat et job : il n'y a plus de transaction partagée avec ces domaines,
 * {@code @Transactional} ne couvre que la base des candidatures. Le candidat et le job sont lus par des
 * appels HTTP synchrones (OpenFeign, services trouvés par leur nom dans Eureka).
 */
@Service
@Transactional
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final CandidateClient candidateClient;
    private final JobClient jobClient;

    public ApplicationService(ApplicationRepository applicationRepository,
                              CandidateClient candidateClient, JobClient jobClient) {
        this.applicationRepository = applicationRepository;
        this.candidateClient = candidateClient;
        this.jobClient = jobClient;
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
     * Business rules (Workshop OpenFeign : candidat et job vérifiés dans leurs microservices) :
     * - the candidate must exist in the candidat service (404)
     * - the job must exist in the job service (404) and be available (409)
     * - a candidate cannot apply twice to the same job (409)
     * - candidat or job service down or unreachable: 503
     * - candidat or job service rejecting the token: 401 / 403 relayed as is (Workshop 6)
     */
    public ApplicationResponse create(ApplicationRequest request) {
        checkCandidateExists(request.candidateId());
        JobDTO job = getJob(request.jobId());
        if (!job.available()) {
            throw new ConflictException("Job " + request.jobId() + " is not available");
        }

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

    /** Appel Feign au microservice candidat : 404 si absent, 401/403 relayés, 503 s'il est injoignable. */
    private void checkCandidateExists(Long candidateId) {
        try {
            candidateClient.findById(candidateId);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Candidate", candidateId);
        } catch (FeignException.Unauthorized ex) {
            // Workshop 6 : jeton absent ou refusé par candidat-service → 401 relayé, pas 503
            throw new RemoteAccessDeniedException("candidat", HttpStatus.UNAUTHORIZED, ex);
        } catch (FeignException.Forbidden ex) {
            throw new RemoteAccessDeniedException("candidat", HttpStatus.FORBIDDEN, ex);
        } catch (FeignException ex) {
            // RetryableException (connexion refusée, timeout), aucune instance dans Eureka (503), erreur 5xx
            throw new ServiceUnavailableException("candidat", ex);
        }
    }

    /** Appel Feign au microservice job : 404 si absent, 401/403 relayés, 503 s'il est injoignable. */
    private JobDTO getJob(Long jobId) {
        try {
            return jobClient.findById(jobId);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Job", jobId);
        } catch (FeignException.Unauthorized ex) {
            throw new RemoteAccessDeniedException("job", HttpStatus.UNAUTHORIZED, ex);
        } catch (FeignException.Forbidden ex) {
            throw new RemoteAccessDeniedException("job", HttpStatus.FORBIDDEN, ex);
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("job", ex);
        }
    }

    private Application getApplication(Long id) {
        return applicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application", id));
    }
}

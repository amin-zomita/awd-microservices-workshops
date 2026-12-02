package com.awd.candidat.service;

import com.awd.candidat.client.JobClient;
import com.awd.candidat.dto.CandidateRequest;
import com.awd.candidat.dto.CandidateResponse;
import com.awd.candidat.dto.JobDTO;
import com.awd.candidat.entity.Address;
import com.awd.candidat.entity.Candidate;
import com.awd.candidat.exception.ConflictException;
import com.awd.candidat.exception.ResourceNotFoundException;
import com.awd.candidat.mapper.CandidatMapper;
import com.awd.candidat.repository.CandidateRepository;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class CandidateService {

    private static final Logger log = LoggerFactory.getLogger(CandidateService.class);

    private final CandidateRepository candidateRepository;
    private final AddressService addressService;
    // Client Feign du microservice job (Workshop OpenFeign), injecté par le constructeur
    private final JobClient jobServiceClient;
    // Microservice : le service candidat ne lit plus la table application (elle n'est plus dans sa base).
    // La vérification "le candidat a des candidatures" se fera plus tard par un appel REST
    // (OpenFeign + Eureka) vers le microservice candidature.

    public CandidateService(CandidateRepository candidateRepository, AddressService addressService,
                            JobClient jobServiceClient) {
        this.candidateRepository = candidateRepository;
        this.addressService = addressService;
        this.jobServiceClient = jobServiceClient;
    }

    @Transactional(readOnly = true)
    public List<CandidateResponse> findAll() {
        return candidateRepository.findAll().stream().map(CandidatMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public CandidateResponse findById(Long id) {
        return CandidatMapper.toResponse(getCandidate(id));
    }

    public CandidateResponse create(CandidateRequest request) {
        if (candidateRepository.existsByEmailIgnoreCase(request.email())) {
            throw new ConflictException("A candidate with email " + request.email() + " already exists");
        }
        Candidate saved = candidateRepository.save(CandidatMapper.toEntity(request));
        return CandidatMapper.toResponse(saved);
    }

    public CandidateResponse update(Long id, CandidateRequest request) {
        Candidate candidate = getCandidate(id);
        if (candidateRepository.existsByEmailIgnoreCaseAndIdNot(request.email(), id)) {
            throw new ConflictException("A candidate with email " + request.email() + " already exists");
        }
        candidate.setFirstname(request.firstname());
        candidate.setLastname(request.lastname());
        candidate.setEmail(request.email());

        if (request.address() != null) {
            if (candidate.getAddress() != null) {
                CandidatMapper.updateEntity(candidate.getAddress(), request.address());
            } else {
                candidate.setAddress(CandidatMapper.toEntity(request.address()));
            }
        }
        return CandidatMapper.toResponse(candidateRepository.saveAndFlush(candidate));
    }

    public void delete(Long id) {
        Candidate candidate = getCandidate(id);
        // cascade also deletes the candidate's address
        candidateRepository.delete(candidate);
    }

    /** Links an existing address to a candidate (replacing any current link). */
    public CandidateResponse assignAddress(Long candidateId, Long addressId) {
        Candidate candidate = getCandidate(candidateId);
        Address address = addressService.getAddress(addressId);

        if (address.getCandidate() != null && !address.getCandidate().getId().equals(candidateId)) {
            throw new ConflictException("Address " + addressId + " is already assigned to candidate "
                    + address.getCandidate().getId());
        }
        candidate.setAddress(address);
        return CandidatMapper.toResponse(candidateRepository.saveAndFlush(candidate));
    }

    /** Unlinks the candidate's address. The address itself is kept. */
    public CandidateResponse removeAddress(Long candidateId) {
        Candidate candidate = getCandidate(candidateId);
        candidate.setAddress(null);
        return CandidatMapper.toResponse(candidateRepository.saveAndFlush(candidate));
    }

    // ---------------------------------------------------------------------------------
    // Workshop OpenFeign - Scénario 1 : lecture des jobs dans le microservice job
    // NOT_SUPPORTED : simple appel HTTP, inutile d'ouvrir une transaction sur la base H2.
    // ---------------------------------------------------------------------------------

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public List<JobDTO> getJobs() {
        return jobServiceClient.findAll();
    }

    /** Lève FeignException.NotFound si le job n'existe pas dans le microservice job. */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public JobDTO getJobById(Long id) {
        return jobServiceClient.findById(id);
    }

    // ---------------------------------------------------------------------------------
    // Workshop OpenFeign - Scénario 2 : jobs favoris d'un candidat
    // ---------------------------------------------------------------------------------

    /**
     * Détails des jobs favoris, relus dans le microservice job.
     * Un favori supprimé entre-temps dans job (404) est ignoré avec un warning : il ne fait
     * pas échouer toute la liste. Job injoignable : l'exception remonte (réponse 503).
     */
    @Transactional(readOnly = true)
    public List<JobDTO> getFavoriteJobs(Long candidateId) {
        Candidate candidate = getCandidate(candidateId);
        List<JobDTO> jobs = new ArrayList<>();
        for (Long jobId : candidate.getFavoriteJobs()) {
            try {
                jobs.add(jobServiceClient.findById(jobId));
            } catch (FeignException.NotFound ex) {
                log.warn("Job favori {} du candidat {} introuvable dans le service job : ignoré", jobId, candidateId);
            }
        }
        return jobs;
    }

    /** Ajoute un job aux favoris (404 si le candidat n'existe pas). L'existence du job est vérifiée avant. */
    public void saveFavoriteJob(Long candidateId, Long jobId) {
        Candidate candidate = getCandidate(candidateId);
        candidate.getFavoriteJobs().add(jobId);
        candidateRepository.save(candidate);
    }

    /** Utilisée dans ce service ; plus tard exposée en REST au microservice candidature. */
    public Candidate getCandidate(Long id) {
        return candidateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate", id));
    }
}

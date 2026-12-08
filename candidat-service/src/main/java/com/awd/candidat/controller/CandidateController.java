package com.awd.candidat.controller;

import com.awd.candidat.dto.CandidateRequest;
import com.awd.candidat.dto.CandidateResponse;
import com.awd.candidat.dto.JobDTO;
import com.awd.candidat.exception.ResourceNotFoundException;
import com.awd.candidat.service.CandidateService;
import feign.FeignException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/candidates")
@Tag(name = "Candidates", description = "Manage candidates and link them to an address")
public class CandidateController {

    // Workshop 6 : autorisations par rôle Keycloak (client candidat-service), vérifiées avant l'appel
    // de la méthode. Lecture : user ou admin. Écriture (POST/PUT/DELETE) : admin. Sinon 403.
    static final String READ = "hasAnyRole('user','admin')";
    static final String WRITE = "hasRole('admin')";

    private final CandidateService candidateService;

    public CandidateController(CandidateService candidateService) {
        this.candidateService = candidateService;
    }

    @PreAuthorize(READ)
    @GetMapping
    @Operation(summary = "List all candidates")
    @ApiResponse(responseCode = "200", description = "List of candidates")
    public List<CandidateResponse> findAll() {
        return candidateService.findAll();
    }

    // ---------------------------------------------------------------------------------
    // Workshop OpenFeign. Pas de conflit avec GET /{id} : Spring MVC préfère toujours le
    // segment littéral "jobs" à la variable {id}. /instance est dans InstanceController.
    // ---------------------------------------------------------------------------------

    @PreAuthorize(READ)
    @GetMapping("/jobs")
    @Operation(summary = "List the jobs of the job microservice (OpenFeign)")
    @ApiResponse(responseCode = "200", description = "List of jobs")
    @ApiResponse(responseCode = "503", description = "Job service unavailable",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public List<JobDTO> getAllJobs() {
        return candidateService.getJobs();
    }

    @PreAuthorize(READ)
    @GetMapping("/jobs/{id}")
    @Operation(summary = "Get a job of the job microservice by id (OpenFeign)")
    @ApiResponse(responseCode = "200", description = "Job found")
    @ApiResponse(responseCode = "404", description = "Job not found",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "503", description = "Job service unavailable",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public JobDTO getJobById(@Parameter(description = "Job id", example = "1") @PathVariable("id") Long id) {
        try {
            return candidateService.getJobById(id);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Job", id);
        }
    }

    @PreAuthorize(READ)
    @GetMapping("/{id}/favorite-jobs")
    @Operation(summary = "List the favorite jobs of a candidate",
            description = "Job details are read from the job microservice; favorites deleted in job are skipped.")
    @ApiResponse(responseCode = "200", description = "Favorite jobs")
    @ApiResponse(responseCode = "404", description = "Candidate not found",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "503", description = "Job service unavailable",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public List<JobDTO> getFavoriteJobs(@Parameter(description = "Candidate id", example = "1") @PathVariable("id") Long id) {
        return candidateService.getFavoriteJobs(id);
    }

    @PreAuthorize(WRITE)
    @PostMapping("/{id}/favorite-jobs/{jobId}")
    @Operation(summary = "Add a job to the candidate's favorites",
            description = "The job is first checked in the job microservice. No request body.")
    @ApiResponse(responseCode = "200", description = "Job saved as favorite")
    @ApiResponse(responseCode = "404", description = "Candidate or job not found")
    @ApiResponse(responseCode = "503", description = "Job service unavailable",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<String> saveFavoriteJob(@Parameter(description = "Candidate id", example = "1") @PathVariable("id") Long id,
                                                  @Parameter(description = "Job id", example = "2") @PathVariable("jobId") Long jobId) {
        // Vérification du job AVANT l'enregistrement : Feign lève NotFound si job répond 404
        try {
            candidateService.getJobById(jobId);
        } catch (FeignException.NotFound ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Job not found with ID: " + jobId);
        }
        candidateService.saveFavoriteJob(id, jobId);
        return ResponseEntity.ok("Job saved as favorite successfully.");
    }

    @PreAuthorize(READ)
    @GetMapping("/{id}")
    @Operation(summary = "Get a candidate by id")
    @ApiResponse(responseCode = "200", description = "Candidate found")
    @ApiResponse(responseCode = "404", description = "Candidate not found",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public CandidateResponse findById(@Parameter(description = "Candidate id", example = "1") @PathVariable Long id) {
        return candidateService.findById(id);
    }

    @PreAuthorize(WRITE)
    @PostMapping
    @Operation(summary = "Create a candidate", description = "The address is optional and is created together with the candidate.")
    @ApiResponse(responseCode = "201", description = "Candidate created")
    @ApiResponse(responseCode = "400", description = "Invalid input",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Email already used",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<CandidateResponse> create(@Valid @RequestBody CandidateRequest request) {
        CandidateResponse created = candidateService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PreAuthorize(WRITE)
    @PutMapping("/{id}")
    @Operation(summary = "Update a candidate",
            description = "Updates the candidate's fields. If an address is given, it updates the current address or creates one.")
    @ApiResponse(responseCode = "200", description = "Candidate updated")
    @ApiResponse(responseCode = "400", description = "Invalid input",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Candidate not found",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Email already used",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public CandidateResponse update(@Parameter(description = "Candidate id", example = "1") @PathVariable Long id,
                                    @Valid @RequestBody CandidateRequest request) {
        return candidateService.update(id, request);
    }

    @PreAuthorize(WRITE)
    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a candidate", description = "Also deletes the candidate's address.")
    @ApiResponse(responseCode = "204", description = "Candidate deleted")
    @ApiResponse(responseCode = "404", description = "Candidate not found",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<Void> delete(@Parameter(description = "Candidate id", example = "1") @PathVariable Long id) {
        candidateService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize(WRITE)
    @PutMapping("/{id}/address/{addressId}")
    @Operation(summary = "Assign an existing address to a candidate")
    @ApiResponse(responseCode = "200", description = "Address assigned")
    @ApiResponse(responseCode = "404", description = "Candidate or address not found",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Address already assigned to another candidate",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public CandidateResponse assignAddress(@Parameter(description = "Candidate id", example = "1") @PathVariable Long id,
                                           @Parameter(description = "Address id", example = "1") @PathVariable Long addressId) {
        return candidateService.assignAddress(id, addressId);
    }

    @PreAuthorize(WRITE)
    @DeleteMapping("/{id}/address")
    @Operation(summary = "Unlink the candidate's address", description = "The address itself is kept.")
    @ApiResponse(responseCode = "200", description = "Address unlinked")
    @ApiResponse(responseCode = "404", description = "Candidate not found",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public CandidateResponse removeAddress(@Parameter(description = "Candidate id", example = "1") @PathVariable Long id) {
        return candidateService.removeAddress(id);
    }
}

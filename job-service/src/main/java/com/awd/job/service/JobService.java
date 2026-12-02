package com.awd.job.service;

import com.awd.job.dto.JobRequest;
import com.awd.job.dto.JobResponse;
import com.awd.job.entity.Job;
import com.awd.job.exception.ConflictException;
import com.awd.job.exception.ResourceNotFoundException;
import com.awd.job.mapper.JobMapper;
import com.awd.job.producer.JobProducer;
import com.awd.job.repository.JobRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class JobService {

    private final JobRepository jobRepository;
    private final CategoryService categoryService;
    // Producteur RabbitMQ (Workshop 5) : publie une notification à chaque création de job
    private final JobProducer jobProducer;
    // Microservice : le service job ne lit plus la table application (elle n'est plus dans sa base).
    // La vérification "le job a des candidatures" se fera plus tard par un appel REST
    // (OpenFeign + Eureka) vers le microservice candidature.

    public JobService(JobRepository jobRepository, CategoryService categoryService, JobProducer jobProducer) {
        this.jobRepository = jobRepository;
        this.categoryService = categoryService;
        this.jobProducer = jobProducer;
    }

    /** Lists jobs, optionally filtered by availability and/or category. */
    @Transactional(readOnly = true)
    public List<JobResponse> search(Boolean available, Long categoryId) {
        if (categoryId != null) {
            categoryService.getCategory(categoryId); // 404 if the category does not exist
        }
        return jobRepository.search(available, categoryId).stream().map(JobMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public JobResponse findById(Long id) {
        return JobMapper.toResponse(getJob(id));
    }

    public JobResponse create(JobRequest request) {
        // 1-2. Création de l'entité, mapping et catégorie existante (404 si absente)
        Job job = new Job();
        JobMapper.updateEntity(job, request, categoryService.getCategory(request.categoryId()));

        // 3. Sauvegarde en MySQL
        Job savedJob = jobRepository.save(job);

        // 4-5. Notification asynchrone dans RabbitMQ (queue jobQueue, consommée par candidat).
        // NB : create() est @Transactional (annotation de classe) ; le message part AVANT le commit
        // MySQL. Envoi et commit ne sont donc pas atomiques : un rollback après l'envoi laisserait
        // une notification pour un job non enregistré (pas d'outbox dans cet atelier).
        jobProducer.envoyerNotification("Nouvelle offre disponible : " + savedJob.getName());

        // 6. Réponse REST habituelle
        return JobMapper.toResponse(savedJob);
    }

    public JobResponse update(Long id, JobRequest request) {
        Job job = getJob(id);
        JobMapper.updateEntity(job, request, categoryService.getCategory(request.categoryId()));
        return JobMapper.toResponse(job);
    }

    /** Opens or closes a job without sending the whole object. */
    public JobResponse setAvailability(Long id, boolean available) {
        Job job = getJob(id);
        job.setAvailable(available);
        return JobMapper.toResponse(job);
    }

    public void delete(Long id) {
        Job job = getJob(id);
        jobRepository.delete(job);
    }

    /** Utilisée dans ce service ; plus tard exposée en REST au microservice candidature. */
    public Job getJob(Long id) {
        return jobRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job", id));
    }
}

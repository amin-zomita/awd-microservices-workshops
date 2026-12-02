package com.awd.job.producer;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

/**
 * Producteur RabbitMQ (Workshop 5) : publie un message texte dans la queue jobQueue.
 * <p>
 * Pas de RabbitMQConfig côté job : Spring Boot configure le RabbitTemplate tout seul. La
 * queue est déclarée par le consommateur (candidat), qu'il faut démarrer en premier. Un
 * message publié vers une queue inexistante est perdu sans erreur côté producteur.
 */
@Service
public class JobProducer {

    public static final String JOB_QUEUE = "jobQueue";

    private final RabbitTemplate rabbitTemplate;

    public JobProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void envoyerNotification(String message) {
        // Exchange par défaut ("") : la clé de routage "jobQueue" désigne directement la queue
        rabbitTemplate.convertAndSend(JOB_QUEUE, message);
        // Confirmation locale de la publication, pas une preuve de consommation
        System.out.println("Notification envoyée à RabbitMQ : " + message);
    }
}

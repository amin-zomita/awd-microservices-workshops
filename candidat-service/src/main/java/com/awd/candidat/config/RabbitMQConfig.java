package com.awd.candidat.config;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Déclaration de la queue RabbitMQ consommée par candidat (Workshop 5).
 * Candidat démarre avant job : la queue existe déjà quand job publie.
 */
@Configuration
public class RabbitMQConfig {

    public static final String JOB_QUEUE = "jobQueue";

    /**
     * Queue durable : sa définition survit au redémarrage du broker. Cela ne garantit pas
     * à lui seul la conservation de tous les messages.
     */
    @Bean
    public Queue jobQueue() {
        return new Queue(JOB_QUEUE, true);
    }
}

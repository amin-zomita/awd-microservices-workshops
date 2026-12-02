package com.awd.candidat.consumer;

import com.awd.candidat.config.RabbitMQConfig;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Consommateur RabbitMQ (Workshop 5) : affiche les notifications publiées par job.
 * Avec plusieurs instances de candidat, chaque message n'est livré qu'à UN seul
 * consommateur de la queue (consommateurs concurrents).
 */
@Service
public class JobConsumer {

    // Port de l'instance, affiché pour voir quelle instance a reçu le message
    private final String port;

    public JobConsumer(@Value("${server.port}") String port) {
        this.port = port;
    }

    @RabbitListener(queues = RabbitMQConfig.JOB_QUEUE)
    public void recevoirNotification(String message) {
        System.out.println("===========================");
        System.out.println("   NOUVELLE NOTIFICATION   ");
        System.out.println("===========================");
        System.out.println(message);
        System.out.println("(reçue par l'instance candidat :" + port + ")");
        System.out.println("===========================");
    }
}

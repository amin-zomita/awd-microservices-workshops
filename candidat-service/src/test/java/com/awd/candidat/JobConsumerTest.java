package com.awd.candidat;

import com.awd.candidat.consumer.JobConsumer;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Test unitaire du consommateur RabbitMQ : sans Spring ni broker, on capture la console. */
class JobConsumerTest {

    @Test
    void afficheLaNotificationEtLInstance() {
        PrintStream original = System.out;
        ByteArrayOutputStream console = new ByteArrayOutputStream();
        System.setOut(new PrintStream(console, true, StandardCharsets.UTF_8));
        try {
            new JobConsumer("8091").recevoirNotification("Nouvelle offre disponible : Java Dev");
        } finally {
            System.setOut(original);
        }

        String out = console.toString(StandardCharsets.UTF_8);
        assertTrue(out.contains("NOUVELLE NOTIFICATION"));
        assertTrue(out.contains("Nouvelle offre disponible : Java Dev"));
        assertTrue(out.contains(":8091"));
    }
}

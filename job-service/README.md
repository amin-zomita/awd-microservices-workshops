# job-service

Microservice de gestion des offres d'emploi et de leurs catégories.

| Élément | Valeur |
|---|---|
| Technologie | Spring Boot 3.5.6 (Java 17) |
| Port | 8082 |
| Nom Eureka | `job` (affiché `JOB`) |
| Base de données | MySQL `awd_job_db` (script `database/awd_job_db.sql`) |

## Lancement

Prérequis : serveur Eureka démarré sur http://localhost:8761 et MySQL (XAMPP) démarré.

```powershell
mvn spring-boot:run
# deuxième instance (autre terminal)
mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8091"
```

- API : http://localhost:8082/api/jobs
- Swagger : http://localhost:8082/swagger-ui.html

## Actuator (observabilité)

Le starter `spring-boot-starter-actuator` expose des endpoints de supervision
sous `/actuator` (configuration : bloc `# Actuator` de `application.properties`).

| URL | Rôle |
|---|---|
| http://localhost:8082/actuator | Liste des endpoints exposés |
| http://localhost:8082/actuator/health | État de santé global (UP/DOWN) et détail de chaque composant (`show-details=always`) |
| http://localhost:8082/actuator/info | Informations `info.app.*` (nom, version, description) |
| http://localhost:8082/actuator/metrics | Liste des métriques (JVM, HTTP, pool JDBC...) |
| http://localhost:8082/actuator/metrics/http.server.requests | Nombre, durée totale et durée max des requêtes HTTP |

Avec `eureka.client.healthcheck.enabled=true`, le client Eureka publie dans le
registre le statut calculé par `/actuator/health` : si un composant est DOWN,
l'instance passe DOWN dans Eureka (et n'est plus proposée aux clients).

### Test de panne MySQL

Arrêter MySQL dans XAMPP : après quelques secondes, `/actuator/health` renvoie
`DOWN` (HTTP 503, composant `db` en erreur) et, au heartbeat suivant (~30 s),
l'instance `JOB` passe DOWN dans Eureka. Au redémarrage de MySQL, elle repasse UP.

## Workshop 5 — RabbitMQ (producteur)

À chaque création d'offre (`POST /api/jobs`), `JobService.create()` enregistre le job
dans MySQL. Ensuite, `producer/JobProducer` publie le texte
`Nouvelle offre disponible : <nom>` dans la queue `jobQueue`, via l'exchange par
défaut (`rabbitTemplate.convertAndSend("jobQueue", message)`). La console affiche
`Notification envoyée à RabbitMQ : ...`.

- Configuration : `spring-boot-starter-amqp`, et `spring.rabbitmq.host/port/username/password`
  (`localhost:5672`, `guest`/`guest`) dans `application.properties`.
- Il n'y a pas de RabbitMQConfig ici : la queue est déclarée par candidat-service, qu'il
  faut démarrer **avant** job. Sinon le message n'est routé nulle part et il est perdu,
  sans erreur.
- L'envoi a lieu dans la transaction de `create()`, avant le commit MySQL : les deux ne
  sont pas atomiques. Si RabbitMQ est arrêté, la création échoue (500, rollback).
- Actuator : `/actuator/health` contient désormais le composant `rabbit`. Si RabbitMQ est
  arrêté, il passe DOWN, et l'instance passe DOWN dans Eureka (healthcheck activé).
- Tests : `JobProducer` est remplacé par un `@MockitoBean`. `createPublishesNotification`
  vérifie le message envoyé, `invalidJobPublishesNothing` vérifie qu'aucun message ne part
  en cas d'erreur.

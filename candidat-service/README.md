# candidat-service

Microservice de gestion des candidats et de leurs adresses.

| Élément | Valeur |
|---|---|
| Technologie | Spring Boot 3.5.6 (Java 17) |
| Port | 8081 |
| Nom Eureka | `candidat` (affiché `CANDIDAT`) |
| Base de données | H2 en mémoire (`candidat_db`) |

## Lancement

Prérequis : serveur Eureka démarré sur http://localhost:8761.

```powershell
mvn spring-boot:run
# deuxième instance (autre terminal)
mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8091"
```

- API : http://localhost:8081/api/candidates
- Swagger : http://localhost:8081/swagger-ui.html
- Instance : http://localhost:8081/api/candidates/instance → `{"service":"candidat","port":8081}`
  (`InstanceController`, sert à voir quelle instance répond derrière l'API Gateway)

## Actuator (observabilité)

Le starter `spring-boot-starter-actuator` expose des endpoints de supervision
sous `/actuator` (configuration : bloc `# Actuator` de `application.properties`).

| URL | Rôle |
|---|---|
| http://localhost:8081/actuator | Liste des endpoints exposés |
| http://localhost:8081/actuator/health | État de santé global (UP/DOWN) et détail de chaque composant (`show-details=always`) |
| http://localhost:8081/actuator/info | Informations `info.app.*` (nom, version, description) |
| http://localhost:8081/actuator/metrics | Liste des métriques (JVM, HTTP, pool JDBC...) |
| http://localhost:8081/actuator/metrics/http.server.requests | Nombre, durée totale et durée max des requêtes HTTP |
| http://localhost:8081/actuator/loggers | Niveaux de log de chaque logger, modifiables à chaud |
| http://localhost:8081/actuator/loggers/com.awd.candidat | Niveau de log du package de l'application |

Avec `eureka.client.healthcheck.enabled=true`, le client Eureka publie dans le
registre le statut calculé par `/actuator/health` : si un composant est DOWN,
l'instance passe DOWN dans Eureka (et n'est plus proposée aux clients).

### HealthIndicator personnalisé

`com.awd.candidat.health.CandidatsHealthIndicator` ajoute le composant
`candidats` à `/actuator/health` : UP avec le nombre de candidats en base
(`CandidateRepository.count()`), DOWN avec le message d'erreur si la base ne répond pas.

### Changer le niveau de log à chaud (PowerShell)

```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8081/actuator/loggers/com.awd.candidat `
  -ContentType "application/json" -Body '{"configuredLevel":"DEBUG"}'
# retour au niveau normal
Invoke-RestMethod -Method Post -Uri http://localhost:8081/actuator/loggers/com.awd.candidat `
  -ContentType "application/json" -Body '{"configuredLevel":"INFO"}'
```

## Workshop 4 — OpenFeign (appels vers le microservice job)

Candidat appelle job par un **client Feign** : `client/JobClient`, annoté
`@FeignClient(name = "job")` **sans url**, activé par `@EnableFeignClients` sur la
classe main. Le nom `job` est résolu par Eureka, puis Spring Cloud LoadBalancer
choisit l'instance. Les jobs reçus sont des `dto/JobDTO` (`id`, `name`,
`description`, `available`, `date`) : ils ne sont jamais persistés ici, et il n'y a
aucun repository Job.

| Méthode | URL | Rôle | Codes |
|---|---|---|---|
| GET | `/api/candidates/jobs` | Liste des jobs (lue dans job) | 200, 503 |
| GET | `/api/candidates/jobs/{id}` | Un job | 200, 404, 503 |
| POST | `/api/candidates/{id}/favorite-jobs/{jobId}` | Ajoute un favori (le job est vérifié dans job **avant** l'enregistrement), sans corps | 200 `Job saved as favorite successfully.`, 404 `Job not found with ID: ...` ou candidat absent, 503 |
| GET | `/api/candidates/{id}/favorite-jobs` | Favoris du candidat avec leurs détails (relus dans job) | 200, 404, 503 |

- Les favoris sont un `@ElementCollection Set<Long> favoriteJobs` de `Candidate`,
  stocké dans la table H2 `candidate_favorite_jobs (candidate_id, job_id)`. Le `Set`
  évite les doublons.
- Un favori supprimé entre-temps dans job (404) est **ignoré** par
  `GET .../favorite-jobs`, avec un warning dans les logs.
- **Job arrêté ou injoignable** : `RemoteServiceExceptionHandler` renvoie un
  **503** `The job service is unavailable, please try again later` au lieu d'une 500.
  Cela couvre la connexion refusée (`RetryableException`), l'absence d'instance
  dans Eureka (503 du LoadBalancer) et les erreurs 5xx.
- Pas de conflit de chemins : `/jobs` est un segment littéral, que Spring MVC
  préfère toujours à `/{id}`. `/instance` est dans `InstanceController`.
- **Attention :** H2 est en mémoire et propre à chaque instance. Avec 8081 et 8091
  derrière la Gateway, un favori n'existe que dans l'instance qui a reçu le POST
  (voir `docs/verification/w4-h2-par-instance.txt`).
- Tests : `CandidatJobFeignTest` remplace le client Feign par un `@MockitoBean`.
  Il couvre la liste, le détail, le 404, l'ajout et la liste des favoris, le favori
  supprimé et le 503.

```powershell
curl http://localhost:8081/api/candidates/jobs
curl -X POST http://localhost:8081/api/candidates/1/favorite-jobs/2
curl http://localhost:8081/api/candidates/1/favorite-jobs
```

## Workshop 5 — RabbitMQ (consommateur)

- `config/RabbitMQConfig` déclare la queue durable `jobQueue` (`new Queue("jobQueue", true)`).
- `consumer/JobConsumer` (`@RabbitListener(queues = "jobQueue")`) affiche chaque
  notification publiée par job-service :

```
===========================
   NOUVELLE NOTIFICATION
===========================
Nouvelle offre disponible : Développeur Java
(reçue par l'instance candidat :8081)
===========================
```

- Si candidat est arrêté, les messages attendent dans la queue (`messages_ready`).
  Ils sont affichés au redémarrage.
- Avec 2 instances (8081, 8091), les messages sont **répartis** entre elles : chacun
  n'est reçu qu'une fois.
- Configuration : `spring-boot-starter-amqp` et `spring.rabbitmq.*` (`localhost:5672`,
  `guest`/`guest`). Le composant `rabbit` apparaît dans `/actuator/health`.
- Tests : `src/test/resources/config/application.properties` désactive le démarrage du
  listener (`spring.rabbitmq.listener.simple.auto-startup=false`), donc aucun broker
  n'est nécessaire. `JobConsumerTest` vérifie l'affichage.

## Sécurité (Workshop 6)

Resource server OAuth2 : toute requête (sauf `/actuator/**`, Swagger et la console H2) exige
`Authorization: Bearer <jeton Keycloak>` du realm `JobBoardKeycloack` (Keycloak sur 8089).
Lecture : rôle client `user` ou `admin` ; écriture (POST/PUT/DELETE) : `admin` ; sinon 403.
Les rôles Keycloak sont convertis en `ROLE_xxx` par `config/KeycloakRoleConverter`. Le jeton
est relayé dans les appels Feign vers job (`config/FeignAuthInterceptor`). Dans Swagger,
**Authorize** permet de coller un jeton. Détails : README racine, section Workshop 6.

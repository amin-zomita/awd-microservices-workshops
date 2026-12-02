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

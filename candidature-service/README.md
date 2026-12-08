# candidature-service

Microservice de gestion des candidatures aux offres d'emploi.

| Élément | Valeur |
|---|---|
| Technologie | Spring Boot 3.5.6 (Java 17) |
| Port | 8085 |
| Nom Eureka | `candidature` (affiché `CANDIDATURE`) |
| Base de données | MySQL `awd_candidature_db` (script `database/awd_candidature_db.sql`) |

## Lancement

Prérequis : serveur Eureka démarré sur http://localhost:8761 et MySQL (XAMPP) démarré.

```powershell
mvn spring-boot:run
# deuxième instance (autre terminal)
mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8095"
```

- API : http://localhost:8085/api/applications
- Swagger : http://localhost:8085/swagger-ui.html

## Actuator (observabilité)

Le starter `spring-boot-starter-actuator` expose des endpoints de supervision
sous `/actuator` (configuration : bloc `# Actuator` de `application.properties`).

| URL | Rôle |
|---|---|
| http://localhost:8085/actuator | Liste des endpoints exposés |
| http://localhost:8085/actuator/health | État de santé global (UP/DOWN) et détail de chaque composant (`show-details=always`) |
| http://localhost:8085/actuator/info | Informations `info.app.*` (nom, version, description) |
| http://localhost:8085/actuator/metrics | Liste des métriques (JVM, HTTP, pool JDBC...) |
| http://localhost:8085/actuator/metrics/http.server.requests | Nombre, durée totale et durée max des requêtes HTTP |

Avec `eureka.client.healthcheck.enabled=true`, le client Eureka publie dans le
registre le statut calculé par `/actuator/health` : si un composant est DOWN,
l'instance passe DOWN dans Eureka (et n'est plus proposée aux clients).

## Workshop 4 — OpenFeign (vérification du candidat et du job)

À la création d'une candidature (`POST /api/applications`), le service vérifie le
candidat et le job dans leurs microservices, via deux clients Feign résolus par
Eureka (sans url) :

- `client/CandidateClient` : `@FeignClient(name = "candidat")`, appelle `GET /api/candidates/{id}` et renvoie un `CandidateDTO` ;
- `client/JobClient` : `@FeignClient(name = "job")`, appelle `GET /api/jobs/{id}` et renvoie un `JobDTO(id, name, available)`.

| Cas | Réponse |
|---|---|
| Candidat et job existants, job disponible | **201** Created |
| Candidat inexistant | **404** `Candidate with id ... not found` |
| Job inexistant | **404** `Job with id ... not found` |
| Job non disponible (`available=false`) | **409** `Job ... is not available` |
| Le candidat a déjà postulé à ce job | **409** |
| Service candidat ou job arrêté ou injoignable | **503** `The candidat/job service is unavailable, please try again later` |

Ces règles remplacent le TODO laissé au Workshop 1 dans `ApplicationService`. Les
tests (`CandidatureServiceIntegrationTest`) remplacent les deux clients Feign par des
`@MockitoBean` (candidat et job valides par défaut) et couvrent les cas 404, 409 et 503.

## Sécurité (Workshop 6)

candidature-service n'exige pas lui-même de jeton (il est protégé par la Gateway), mais il
relaie l'en-tête `Authorization` reçu dans ses appels Feign (`config/FeignAuthInterceptor`).
Un 401 ou 403 renvoyé par candidat ou job est renvoyé tel quel (et non converti en 503).

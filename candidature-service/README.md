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
mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8091"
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


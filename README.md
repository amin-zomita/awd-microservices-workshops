# Architecture Web Distribuée — Ateliers Eureka et Actuator

Plateforme de recrutement découpée en **6 microservices indépendants** :
un registre de découverte **Eureka** et cinq services métier écrits en
**Spring Boot**, **Node.js** et **Python**, tous enregistrés dans Eureka et
supervisés (atelier Actuator).

## Membres de l'équipe

- amin zomita
- NOM Prénom
- NOM Prénom
- NOM Prénom

## Services

| Service | Technologie | Port | Nom Eureka | Base de données |
|---|---|---|---|---|
| `eureka-server` | Spring Boot 3.5.6 + Spring Cloud Netflix Eureka Server | 8761 | — (serveur) | — |
| `candidat-service` | Spring Boot 3.5.6 + Actuator | 8081 | `CANDIDAT` | H2 en mémoire (`candidat_db`) |
| `job-service` | Spring Boot 3.5.6 + Actuator | 8082 | `JOB` | MySQL `awd_job_db` |
| `candidature-service` | Spring Boot 3.5.6 + Actuator | 8085 | `CANDIDATURE` | MySQL `awd_candidature_db` |
| `meeting-service` | Node.js / Express 5 + eureka-js-client | 8083 | `MEETING` | — |
| `notification-service` | Python 3.14 / FastAPI + py-eureka-client 0.13.3 | 8084 | `NOTIFICATION` | — |

## Architecture

Chaque service est un **projet indépendant** : son propre `pom.xml`,
`package.json` ou environnement virtuel Python, sans projet parent ni module
commun ni dépendance entre projets. Chacun se construit, se lance et se déploie
séparément ; ils ne se connaissent que par leur **nom logique** dans Eureka.

```
                        +-------------------------------+
                        |        eureka-server          |
                        |   registre  :8761             |
                        |   tableau de bord + /eureka   |
                        +---------------+---------------+
                                        ^
            inscription + heartbeats    |    (toutes les 30 s ; statut UP/DOWN
            récupération du registre    |     issu de /actuator/health ou /health)
     +-----------------+----------------+----------------+-----------------+
     |                 |                |                |                 |
+----+------+    +-----+-----+    +-----+------+   +-----+-----+    +------+-------+
| CANDIDAT  |    |    JOB    |    | CANDIDATURE|   |  MEETING  |    | NOTIFICATION |
| Spring    |    | Spring    |    | Spring     |   | Node.js   |    | Python       |
| :8081     |    | :8082     |    | :8085      |   | :8083     |    | :8084        |
| (:8091)   |    |           |    |            |   | (:8093)   |    | (:8094)      |
+----+------+    +-----+-----+    +-----+------+   +-----------+    +--------------+
     |                 |                |
  [H2 mémoire]   [MySQL awd_job_db] [MySQL awd_candidature_db]
                       \________________/
                         XAMPP :3306
```

## Démarrage

Ordre : **MySQL → eureka-server → services Spring → meeting → notification**,
chaque service dans son propre terminal PowerShell.

Si PowerShell refuse d'exécuter les scripts (`npm`, `Activate.ps1`), une seule fois :

```powershell
Set-ExecutionPolicy -Scope CurrentUser RemoteSigned
```

1. **MySQL** : démarrer MySQL dans le panneau XAMPP (ou `C:\xampp\mysql_start.bat`).
   Optionnel : importer `job-service/database/awd_job_db.sql` et
   `candidature-service/database/awd_candidature_db.sql` (sinon les bases sont
   créées vides automatiquement).
2. **eureka-server**
   ```powershell
   cd eureka-server; mvn spring-boot:run
   ```
   Tableau de bord : http://localhost:8761
3. **Services Spring** (un terminal chacun)
   ```powershell
   cd candidat-service;    mvn spring-boot:run
   cd job-service;         mvn spring-boot:run
   cd candidature-service; .\mvnw spring-boot:run
   ```
   Deuxième instance (exemple avec candidat) :
   ```powershell
   cd candidat-service; mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8091"
   # ou, après mvn package : java -jar target\candidat-service-0.0.1-SNAPSHOT.jar --server.port=8091
   ```
4. **meeting-service**
   ```powershell
   cd meeting-service; npm install; npm start          # instance 1 : 8083
   cd meeting-service; $env:PORT=8093; npm start       # instance 2 : 8093 (autre terminal)
   ```
5. **notification-service**
   ```powershell
   cd notification-service
   py -3.14 -m venv .venv                               # première fois seulement
   .\.venv\Scripts\Activate.ps1
   pip install -r requirements.txt                      # première fois seulement
   python main.py                                       # instance 1 : 8084
   $env:PORT=8094; python main.py                       # instance 2 : 8094 (autre terminal, venv activé)
   ```

Arrêt : `Ctrl+C` dans chaque terminal (meeting et notification se désinscrivent
alors proprement d'Eureka).

---

## Atelier Eureka

- `eureka-server` est un serveur Spring Cloud Netflix Eureka
  (`@EnableEurekaServer`) qui ne s'enregistre pas lui-même.
- Les services Spring s'inscrivent via `spring-cloud-starter-netflix-eureka-client`
  (`spring.application.name` = nom Eureka) ; Node.js via `eureka-js-client` ;
  Python via `py-eureka-client`. Eureka est donc **indépendant du langage** :
  il suffit de parler son API REST.
- Chaque instance a un `instanceId` qui contient le port : plusieurs instances
  d'un même service (ex. MEETING 8083 et 8093) coexistent dans le registre.
- Registre en JSON : `curl -H "Accept: application/json" http://localhost:8761/eureka/apps`

![Dashboard Eureka](docs/eureka-dashboard.png)

---

## Atelier Actuator

### Endpoints exposés (services Spring)

Configuration ajoutée dans un bloc `# Actuator` de chaque `application.properties` :

```properties
management.endpoints.web.exposure.include=health,info,metrics   # + loggers pour candidat
management.endpoint.health.show-details=always
eureka.client.healthcheck.enabled=true
management.info.env.enabled=true
info.app.name=... / info.app.version=1.0.0 / info.app.description=...
```

| Endpoint | candidat :8081 | job :8082 | candidature :8085 | Rôle |
|---|---|---|---|---|
| `/actuator/health` | ✔ | ✔ | ✔ | Santé globale + composants (`db`, `diskSpace`, `ping`, `discoveryComposite`...) |
| `/actuator/info` | ✔ | ✔ | ✔ | Nom, version, description (`info.app.*`), + équipe pour candidat |
| `/actuator/metrics` | ✔ | ✔ | ✔ | Métriques Micrometer (JVM, HTTP, Hikari...) |
| `/actuator/loggers` | ✔ | — | — | Lecture / modification à chaud des niveaux de log |

### Statuts de santé

| Statut | Signification | Code HTTP de `/actuator/health` |
|---|---|---|
| `UP` | Le composant fonctionne | 200 |
| `DOWN` | Le composant est en panne (ex. base injoignable) | 503 |
| `OUT_OF_SERVICE` | Retiré volontairement du service (maintenance) | 503 |
| `UNKNOWN` | État indéterminé | 200 |

Le statut global est l'agrégation des composants : un seul composant `DOWN`
rend le service `DOWN`. Avec `eureka.client.healthcheck.enabled=true`, ce statut
est **propagé dans Eureka** : une instance `DOWN` n'est plus proposée aux clients.

### Test de panne MySQL (job-service)

1. Avec tous les services UP, arrêter MySQL dans XAMPP.
2. `http://localhost:8082/actuator/health` passe à `DOWN` (HTTP 503) : le
   composant `db` signale l'erreur de connexion JDBC.
3. Au heartbeat suivant (≤ 30 s), l'instance `JOB` apparaît **DOWN** dans le
   tableau de bord Eureka et dans `/eureka/apps/JOB`.
4. Redémarrer MySQL : job repasse `UP` dans Actuator puis dans Eureka.

**Résultat mesuré** (2 décembre 2026) — MySQL arrêté à 16:53:16 avec
`mysqladmin -u root shutdown` (le script XAMPP `mysql_stop.bat` est inutilisable
sur cette installation : il appelle `@@BITROCK_INSTALLDIR@@\killprocess.bat`,
un chemin jamais renseigné), relevé 90 s plus tard :

| Vérification | Résultat | Fichier |
|---|---|---|
| `GET :8082/actuator/health` | **HTTP 503**, `"status": "DOWN"`, `db` → `CannotGetJdbcConnectionException: Failed to obtain JDBC Connection` (réponse en ~30 s = `connectionTimeout` Hikari) | `docs/verification/job-health-mysql-down.json` |
| `GET :8761/eureka/apps/JOB` | instance `localhost:job:8082` → **`DOWN`** | `docs/verification/eureka-job-mysql-down.json` |
| Redémarrage (`mysql_start.bat`) | MySQL écoute à 16:56:08, `JOB` repasse **`UP`** dans Eureka à 16:56:33 (~25 s, heartbeat suivant) | `docs/verification/job-health-mysql-retour.json` |

Captures :

![Actuator health de job DOWN](docs/actuator-health-job-down.png)

![Eureka : job DOWN](docs/eureka-job-down.png)

### HealthIndicator personnalisé (candidat-service)

`com.awd.candidat.health.CandidatsHealthIndicator` (`@Component`,
`implements HealthIndicator`) interroge `CandidateRepository.count()` :

- `UP` avec le détail `"candidats": <nombre>` si la base répond ;
- `DOWN` avec le message d'erreur sinon.

Spring le nomme d'après la classe sans le suffixe `HealthIndicator` : il
apparaît dans `/actuator/health` sous le composant **`candidats`**.

Réponse mesurée (extrait de `docs/verification/candidat-health.json`, 4 candidats
insérés par `data.sql`) :

```json
"candidats": { "status": "UP", "details": { "candidats": 4 } }
```

### Loggers (candidat-service)

```powershell
# niveau actuel du package de l'application
Invoke-RestMethod http://localhost:8081/actuator/loggers/com.awd.candidat
# passage en DEBUG à chaud, sans redémarrage
Invoke-RestMethod -Method Post -Uri http://localhost:8081/actuator/loggers/com.awd.candidat `
  -ContentType "application/json" -Body '{"configuredLevel":"DEBUG"}'
# retour à INFO
Invoke-RestMethod -Method Post -Uri http://localhost:8081/actuator/loggers/com.awd.candidat `
  -ContentType "application/json" -Body '{"configuredLevel":"INFO"}'
```

Le POST renvoie `204 No Content` ; le changement est immédiat et perdu au redémarrage.

### Santé des services Node.js et Python

Actuator n'existe que dans Spring : meeting et notification exposent à la main
deux routes équivalentes, déclarées à Eureka.

| Service | `GET /health` | `GET /info` | Déclaration Eureka |
|---|---|---|---|
| meeting (Node.js) | `200 {"status":"UP"}` | nom, version, description lus dans `package.json` | `healthCheckUrl` / `statusPageUrl` (eureka-js-client) |
| notification (Python) | `200 {"status":"UP"}` | constantes `APP_NAME`, `APP_VERSION` (1.0.0), `APP_DESCRIPTION` de `main.py` | `health_check_url` / `status_page_url` (`init_async`) |

Les URL déclarées sont visibles dans `http://localhost:8761/eureka/apps`
(champs `healthCheckUrl` et `statusPageUrl`), et le lien de l'instance dans le
tableau de bord ouvre désormais `/info`.

### Question : métriques `http.server.requests`

> Appeler 10 fois `GET http://localhost:8081/api/candidates`, puis consulter
> `/actuator/metrics/http.server.requests` et
> `/actuator/metrics/http.server.requests?tag=status:200`.

Valeurs mesurées sur une instance candidat fraîchement démarrée
(`docs/verification/candidat-metrics-*.json`) :

| Requête | COUNT | TOTAL_TIME (s) | MAX (s) |
|---|---|---|---|
| `/actuator/metrics/http.server.requests` | 10 | 0,1901838 | 0,1166249 |
| `/actuator/metrics/http.server.requests?tag=status:200` | 11 | 0,225959 | 0,1166249 |

**Explication.** `http.server.requests` est un *timer* Micrometer : `COUNT` est le
nombre de requêtes HTTP traitées, `TOTAL_TIME` la somme de leurs durées et `MAX`
la durée de la plus lente (fenêtre glissante récente) ; la durée moyenne vaut
TOTAL_TIME / COUNT ≈ 19 ms, la première requête (≈ 117 ms, initialisation de
Hibernate et du DispatcherServlet) étant bien plus lente que les suivantes. Le
filtre `tag=status:200` ne garde que les réponses 200 : on trouve 11 et non 10 car
la première consultation de `/actuator/metrics/http.server.requests` (elle-même
répondue en 200) a été enregistrée entre-temps — une requête n'est comptée
qu'une fois sa réponse envoyée, d'où son absence du premier relevé.

---

## Vérifications

Réponses JSON relevées lors de la vérification finale (2 décembre 2026) dans
[`docs/verification/`](docs/verification/) :

| Vérification | Résultat | Fichier(s) |
|---|---|---|
| Tests Maven (`mvn clean test`) | candidat 5/5, job 5/5, candidature 6/6 | — |
| Santé candidat (H2 + `candidats`) | UP, `candidats: 4` | `candidat-health.json` |
| Santé job / candidature (`db` MySQL) | UP, `database: MySQL` | `job-health.json`, `candidature-health.json` |
| Info des 3 services Spring | nom, version 1.0.0, description (+ équipe) | `*-info.json` |
| Loggers `com.awd.candidat` | INFO → DEBUG (POST 204) → INFO (POST 204) | `candidat-loggers-{avant,debug,info}.json` |
| meeting `/health` et `/info` (8083, 8093) | `{"status":"UP"}`, infos de `package.json` | `meeting-*.json` |
| notification `/health` et `/info` | `{"status":"UP"}`, version 1.0.0 | `notification-*.json` |
| Registre Eureka | 5 applications / 6 instances UP (CANDIDAT, JOB, CANDIDATURE, MEETING ×2, NOTIFICATION) ; `healthCheckUrl`/`statusPageUrl` = `/health` et `/info` pour MEETING et NOTIFICATION | `eureka-apps.json`, `eureka-apps-final.json` |
| Panne MySQL | job DOWN (503) puis UP ; JOB DOWN puis UP dans Eureka | `job-health-mysql-*.json`, `eureka-job-mysql-down.json` |

`eureka-server` n'apparaît pas dans le registre : il est configuré pour ne pas
s'enregistrer lui-même (`eureka.client.register-with-eureka=false`).

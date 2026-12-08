# Architecture Web Distribuée — Ateliers Eureka, Actuator, API Gateway, OpenFeign, RabbitMQ et Keycloak

Plateforme de recrutement découpée en **7 microservices indépendants** :
un registre de découverte **Eureka**, une **API Gateway** (point d'entrée unique)
et cinq services métier écrits en **Spring Boot**, **Node.js** et **Python**.
Tous s'enregistrent dans Eureka et sont supervisés (atelier Actuator) ; candidat et
candidature appellent les autres services en REST synchrone avec OpenFeign, et job
notifie candidat de façon asynchrone via RabbitMQ. Depuis le Workshop 6, la Gateway
et candidat-service exigent un jeton JWT émis par **Keycloak** (OAuth2 / OpenID Connect).

## Membres de l'équipe

- amin zomita
- NOM Prénom
- NOM Prénom
- NOM Prénom

## Services

| Service | Technologie | Port | Nom Eureka | Base de données |
|---|---|---|---|---|
| `eureka-server` | Spring Boot 3.5.6 + Spring Cloud Netflix Eureka Server | 8761 | — (serveur) | — |
| `gateway-service` | Spring Boot 3.5.6 + Spring Cloud Gateway Server WebFlux | 8090 (*) | `GATEWAY` | — |
| `candidat-service` | Spring Boot 3.5.6 + Actuator + OpenFeign (→ job) + AMQP (consommateur `jobQueue`) | 8081 | `CANDIDAT` | H2 en mémoire (`candidat_db`) |
| `job-service` | Spring Boot 3.5.6 + Actuator + AMQP (producteur `jobQueue`) | 8082 | `JOB` | MySQL `awd_job_db` |
| `candidature-service` | Spring Boot 3.5.6 + Actuator + OpenFeign (→ candidat, job) | 8085 | `CANDIDATURE` | MySQL `awd_candidature_db` |
| `meeting-service` | Node.js / Express 5 + eureka-js-client | 8083 | `MEETING` | — |
| `notification-service` | Python 3.14 / FastAPI + py-eureka-client 0.13.3 | 8084 | `NOTIFICATION` | — |
| Keycloak (serveur d'identité, `C:\tools\keycloak-26.8.2`, voir [`keycloak/`](keycloak/README.md)) | Keycloak 26.8.2 (Quarkus), JDK 17 du poste | 8089 (console `admin`/`admin`) | — | realm `JobBoardKeycloack` (H2 de dev de Keycloak) |
| RabbitMQ (broker, service Windows) | RabbitMQ 4.4.1 / Erlang 28 | 5672 (AMQP), 15672 (interface web, `guest`/`guest`) | — | queue durable `jobQueue` |

(*) Le port 8085 de l'énoncé est déjà pris par candidature-service, et le 8080 par
le listener Oracle (`TNSLSNR.EXE`) du poste : la Gateway écoute donc sur 8090.

## Architecture

Chaque service est un **projet indépendant** : son propre `pom.xml`,
`package.json` ou environnement virtuel Python, sans projet parent ni module
commun ni dépendance entre projets. Chacun se construit, se lance et se déploie
séparément ; ils ne se connaissent que par leur **nom logique** dans Eureka.

```
                          client HTTP
                              |
                   +----------v-----------+   lb://nom  -> instances lues dans Eureka
                   |   GATEWAY :8090      |   Round Robin (Random pour candidat en option)
                   +----------+-----------+
                              | routes /api/candidates, /api/jobs, /api/applications...
                              v  (vers les services ci-dessous)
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

Ordre : **MySQL → RabbitMQ → Keycloak → eureka-server → services Spring (candidat avant job) → meeting → notification → gateway**,
chaque service dans son propre terminal PowerShell.

Si PowerShell refuse d'exécuter les scripts (`npm`, `Activate.ps1`), une seule fois :

```powershell
Set-ExecutionPolicy -Scope CurrentUser RemoteSigned
```

1. **MySQL** : démarrer MySQL dans le panneau XAMPP (ou `C:\xampp\mysql_start.bat`).
   Optionnel : importer `job-service/database/awd_job_db.sql` et
   `candidature-service/database/awd_candidature_db.sql` (sinon les bases sont
   créées vides automatiquement).
   **RabbitMQ** : le service Windows doit tourner (vérifier http://localhost:15672,
   `guest`/`guest`) ; candidat déclare `jobQueue`, il démarre donc avant job.
   **Keycloak** (Workshop 6) : `keycloak\start-keycloak.cmd` (port 8089), puis la
   première fois `keycloak\setup-realm.cmd` (realm, clients, rôles, utilisateurs, secrets
   dans `keycloak\secrets.local.txt`). Détails : [`keycloak/README.md`](keycloak/README.md).
   Les services démarrent sans Keycloak, mais aucun jeton ne peut alors être obtenu.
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

6. **gateway-service**
   ```powershell
   cd gateway-service; .\mvnw spring-boot:run                                    # port 8090, routes dynamiques
   ```
   Profils et options : voir [`gateway-service/README.md`](gateway-service/README.md).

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

## Workshop 3 — API Gateway

Projet indépendant `gateway-service` (détails dans son
[README](gateway-service/README.md)). Écarts avec l'énoncé, imposés par les versions :
`spring-cloud-starter-gateway-server-webflux` (l'ancien `spring-cloud-starter-gateway`
est déprécié), préfixe `spring.cloud.gateway.server.webflux.routes[...]`,
`@EnableDiscoveryClient` (`@EnableEurekaClient` n'existe plus) et port 8090 (8085 et 8080 déjà pris).

### Routes et modes de configuration

Les chemins sont ceux des contrôleurs, sans réécriture :

| Route | Chemins | Service |
|---|---|---|
| `candidat` | `/api/candidates/**`, `/api/addresses/**` | candidat |
| `job` | `/api/jobs/**`, `/api/categories/**` | job |
| `candidature` | `/api/applications/**` | candidature |
| `meeting` | `/api/meetings/**` | meeting |
| `notification` | `/api/notifications/**` | notification |

| Profil | Fichier | Mode |
|---|---|---|
| *(aucun)* = `default` | `application-default.properties` | dynamique, méthode 2 (properties, `lb://`) |
| `static` | `application-static.properties` | statique (`http://localhost:PORT`) |
| `java-routes` | `GatewayRoutesConfig` (`@Bean RouteLocator`) | dynamique, méthode 1 (classe Java, `lb://`) |

Les routes `lb://` par défaut sont dans `application-default.properties` : Spring
n'active le profil `default` que si aucun autre profil n'est demandé. Avec `static`
ou `java-routes`, elles ne sont donc pas chargées. Vérifié avec
`/actuator/gateway/routes` : chaque profil charge exactement 5 routes
(`w3-routes.json`, `w3-static-routes.json`, `w3-java-routes-routes.json`).

### Partie 3 — 2.a : logs de routage

```properties
logging.level.org.springframework.cloud.gateway=DEBUG
logging.level.reactor.netty.http.client=DEBUG
logging.level.org.springframework.cloud.gateway.filter.ReactiveLoadBalancerClientFilter=TRACE
logging.level.org.springframework.cloud.loadbalancer=DEBUG
```

Pour chaque requête, la console affiche la route retenue (`Route matched: candidat`),
l'URL résolue par le load balancer (`LoadBalancerClientFilter url chosen:
http://192.168.44.1:8091/...`) et la connexion Netty ouverte vers cette instance
(`R:/192.168.44.1:8091`).

### Partie 3 — 2.b : algorithme de load balancing observé

Deux instances de candidat (8081 et 8091) sont inscrites dans Eureka. On fait
**6 appels successifs** à `GET /api/candidates/instance` via la Gateway. Cet
endpoint, ajouté à candidat-service, renvoie le port de l'instance qui répond.

**Séquence mesurée : 8091 → 8081 → 8091 → 8081 → 8091 → 8081**
(`docs/verification/w3-roundrobin-logs.txt`, lignes `url chosen`).

Les instances sont choisies **à tour de rôle**, de façon strictement alternée :
c'est l'algorithme **Round Robin**. C'est le comportement par défaut de Spring
Cloud LoadBalancer, utilisé par la Gateway pour toute URI `lb://`. Son
`RoundRobinLoadBalancer` incrémente un compteur partagé à chaque requête et
prend l'instance `compteur % nombre d'instances`. La première instance de la
séquence dépend donc des requêtes précédentes, mais l'alternance reste régulière.

### Partie 3 — 3 : autres types de load balancing et Random pour candidat

| Algorithme | Principe | Dans Spring Cloud LoadBalancer |
|---|---|---|
| **Round Robin** | Chaque instance à tour de rôle | ✔ `RoundRobinLoadBalancer` (défaut) |
| **Random** | Instance tirée au hasard | ✔ `RandomLoadBalancer` |
| **Weighted** (Round Robin pondéré) | Plus de requêtes vers les instances les plus puissantes | ✔ supplier `withWeighted()` (poids lu dans les métadonnées) |
| **Least connections** / temps de réponse | Instance la moins chargée ou la plus rapide | ✘ (à coder via un `ReactorServiceInstanceLoadBalancer` personnalisé ; présent dans Nginx, HAProxy, Envoy) |
| **IP hash** / sticky session | Un même client revient toujours sur la même instance | ≈ supplier `withRequestBasedStickySession()` (cookie `sc-lb-instance-id`) et `withSameInstancePreference()` |
| **Zone preference** | Priorité aux instances de la même zone ou du même datacenter | ✔ supplier `withZonePreference()` |
| **Health-check based** | Seules les instances saines sont proposées | ✔ supplier `withHealthChecks()` |

Spring Cloud LoadBalancer fournit nativement **deux algorithmes** (RoundRobin et
Random). Les autres stratégies sont des **filtres sur la liste d'instances**
(`ServiceInstanceListSupplier`) : same-instance, zone, health-check, sticky
session par requête et weighted. Ces filtres se combinent avec l'un des deux
algorithmes.

**Configuration Random appliquée uniquement à candidat** (`gateway-service/.../config`) :

```java
// Sans @Configuration : hors du contexte principal, donc pas appliquée à tous les services
public class RandomLoadBalancerConfig {
    @Bean
    public ReactorLoadBalancer<ServiceInstance> randomLoadBalancer(Environment env, LoadBalancerClientFactory factory) {
        String name = env.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
        return new RandomLoadBalancer(factory.getLazyProvider(name, ServiceInstanceListSupplier.class), name);
    }
}

@Configuration
@ConditionalOnProperty(name = "app.lb.candidat-random", havingValue = "true")
@LoadBalancerClient(name = "candidat", configuration = RandomLoadBalancerConfig.class)
public class CandidatLoadBalancerConfig { }
```

On compare les deux algorithmes sans toucher au code : `app.lb.candidat-random=false`
(défaut) donne le Round Robin, `--app.lb.candidat-random=true` donne le Random.

Mesure avec la Gateway relancée en `--app.lb.candidat-random=true`, et deux
instances de candidat (8081/8091) et de job (8082/8092) :

| Service | Appels | Séquence mesurée | Algorithme |
|---|---|---|---|
| candidat | 10 × `/api/candidates/instance` | **8081 8091 8081 8081 8091 8081 8081 8081 8091 8091** | Random : pas d'alternance, répétitions (3 × 8081 d'affilée) |
| job | 6 × `/api/jobs` | **8092 8082 8092 8082 8092 8082** | toujours Round Robin |

Le Random ne s'applique donc **qu'à candidat**
(`docs/verification/w3-random.txt`).

### Statique ou dynamique ? (tableau de l'énoncé complété)

| Approche | Utilise Eureka ? | Avantages | Inconvénients | Nos observations |
|---|---|---|---|---|
| **Dynamique** avec `lb://candidat` (profil par défaut ou `java-routes`) | ✅ Oui | Pas besoin de connaître l'URL exacte du microservice (utile en production avec plusieurs instances). Facilite le **load balancing**. | Dépendance à Eureka. Temps de découverte initial. | Alternance 8081/8091 sans rien configurer. Il faut **~30 s** après le démarrage de la Gateway (ou d'une nouvelle instance) avant que le registre local soit à jour. Avant, la route ne trouve pas l'instance. |
| **Statique** avec `uri("http://localhost:8081")` (profil `static`) | ❌ Non | Simple à configurer et rapide. Fonctionne même sans Eureka. | Si l'IP ou le port du microservice change, la Gateway ne pourra plus le trouver. | 4 appels donnent **8081, 8081, 8081, 8081** : l'instance 8091, pourtant UP, n'est jamais utilisée. Pas de répartition de charge. |

### Vérifications Workshop 3

Tests effectués le 2 décembre 2026, Gateway lancée sur le port 8090 :

| Vérification | Résultat | Fichier |
|---|---|---|
| `mvnw clean package` gateway-service | OK (1 test : contexte) | — |
| `mvn clean test` candidat-service (endpoint `/instance` ajouté) | OK, 6/6 | — |
| `/api/candidates`, `/api/addresses` via Gateway | 200 (4 candidats, 3 adresses) | `w3-candidates.json`, `w3-addresses.json` |
| `/api/jobs`, `/api/categories` via Gateway | 200 (5 offres, 3 catégories) | `w3-jobs.json`, `w3-categories.json` |
| `/api/applications` via Gateway | 200 (5 candidatures) | `w3-applications.json` |
| `/api/meetings/hello`, `/api/notifications/hello` via Gateway | 200 | `w3-meetings-hello.json`, `w3-notifications-hello.json` |
| `/actuator/gateway/routes` | 5 routes `lb://` | `w3-routes.json` |
| Round Robin candidat (6 appels) | 8091 8081 8091 8081 8091 8081 | `w3-roundrobin-logs.txt` |
| Random candidat (10 appels) + job en Round Robin | voir ci-dessus | `w3-random.txt` |
| Profil `static` | 5 routes `http://localhost:*`, `/api/jobs` → 200 | `w3-static-*.json` |
| Profil `java-routes` | 5 routes `lb://`, `/api/applications` → 200, alternance 8081/8091 | `w3-java-routes-*.json` |
| Eureka | GATEWAY + 7 instances UP (candidat ×2, job ×2, candidature, meeting, notification) | `w3-eureka-apps.json` |

---

## Workshop 4 — OpenFeign

### Synchrone ou asynchrone

| Mode | Principe | Usage typique |
|---|---|---|
| **Synchrone** (HTTP/REST, ici OpenFeign) | L'appelant attend la réponse avant de continuer | Lecture en temps réel, vérification avant d'agir : candidat lit les jobs, candidature vérifie le candidat et le job |
| **Asynchrone** (messages : RabbitMQ, Kafka...) | L'appelant publie un message et continue sans attendre | Traitements découplés : e-mails, notifications, tâches planifiées |

Le synchrone est simple et donne une réponse immédiate, mais il **couple les
services dans le temps** : si job est arrêté, l'appel échoue (d'où les réponses 503
ci-dessous).

### Principe de Feign

Feign est un **client HTTP déclaratif**. On écrit une interface Java annotée
(`@FeignClient`, `@GetMapping`, `@PathVariable`) et `@EnableFeignClients` génère
l'implémentation au démarrage. L'appel `jobClient.findById(3)` devient alors
`GET http://<instance job>/api/jobs/3`, et le JSON reçu est converti en `JobDTO`.
Une réponse 404 lève `FeignException.NotFound`, une connexion refusée lève
`RetryableException`.

### Pourquoi `@FeignClient(name = "job")` sans `url`

L'énoncé utilise `url = "http://localhost:8082"`, une adresse figée comme la route
statique du Workshop 3. Nous utilisons l'évolution qu'il cite : **sans url**, `job`
est le nom Eureka du service. Spring Cloud LoadBalancer choisit l'une de ses
instances (Round Robin), comme `lb://job` dans la Gateway. Aucun port n'est donc
codé en dur, et une 2e instance (8092) est utilisée sans rien changer. La
contrepartie est la dépendance à Eureka : au démarrage, il faut attendre
**~30 s** que le registre soit récupéré.

### Endpoints ajoutés

| Service | Méthode | URL | Appel Feign |
|---|---|---|---|
| candidat | GET | `/api/candidates/jobs` | `JobClient.findAll()` → `GET /api/jobs` |
| candidat | GET | `/api/candidates/jobs/{id}` | `JobClient.findById(id)` → `GET /api/jobs/{id}` |
| candidat | POST | `/api/candidates/{id}/favorite-jobs/{jobId}` | vérifie le job, puis l'ajoute au `@ElementCollection Set<Long> favoriteJobs` |
| candidat | GET | `/api/candidates/{id}/favorite-jobs` | un `findById` par favori |
| candidature | POST | `/api/applications` (existant) | `CandidateClient.findById` + `JobClient.findById` avant l'enregistrement |

Les chemins `/jobs...` n'entrent pas en conflit avec `/{id}`, car Spring MVC
préfère toujours un segment littéral à une variable. Via la Gateway, ces URL
passent par la route `candidat` (`/api/candidates/**`), sans configuration
supplémentaire.

### Gestion des erreurs (404 / 409 / 503, sans Resilience4j)

| Situation | candidat | candidature |
|---|---|---|
| Job inexistant (job répond 404) | `GET /jobs/{id}` → 404 ; `POST favori` → 404 `Job not found with ID: ...` (rien n'est enregistré) | 404 `Job with id ... not found` |
| Candidat inexistant | 404 | 404 `Candidate with id ... not found` |
| Job non disponible | (pas de règle : un job fermé peut rester en favori) | 409 `Job ... is not available` |
| Favori supprimé ensuite dans job | ignoré dans `GET .../favorite-jobs`, warning dans les logs | — |
| Service appelé arrêté ou injoignable | 503 `The job service is unavailable...` (`RemoteServiceExceptionHandler`) | 503 `The candidat/job service is unavailable...` (`ServiceUnavailableException`) |

Deux variantes de panne ont été observées quand job est arrêté
(`docs/verification/w4-job-arrete-logs.txt`). D'abord **status -1**, une connexion
refusée, tant que l'instance reste dans le cache du registre et du LoadBalancer
(~75 s). Ensuite **status 503**, « Load balancer does not contain an instance for
the service job ». Dans les deux cas, la réponse au client est **503**, et non 500.

### Extension à candidature (TODO du Workshop 1 levé)

`ApplicationService.create` vérifie désormais, dans l'ordre : le candidat existe,
le job existe, le job est disponible, le candidat n'a pas déjà postulé. Ensuite
seulement, il enregistre la candidature. Le commentaire « À compléter à la séance
OpenFeign » a été supprimé.

### Observation : H2 en mémoire = une base par instance

Avec deux instances de candidat (8081, 8091) derrière la Gateway, un favori ajouté
par `POST :8090/api/candidates/2/favorite-jobs/3` n'est écrit **que dans l'instance
qui a reçu la requête** (8081). Quatre `GET :8090/api/candidates/2/favorite-jobs`
donnent **0, 1, 0, 1** favoris. Le Round Robin alterne entre l'instance qui a le
favori et celle qui ne l'a pas (`docs/verification/w4-h2-par-instance.txt`). Un
service avec état ne peut monter en charge que si ses instances partagent leurs
données, par exemple via une base MySQL commune comme job et candidature.

### Vérifications Workshop 4

Tests du 2 décembre 2026. MySQL (XAMPP), eureka, job 8082, candidat 8081,
candidature 8085, gateway 8090. Données de job : 3 catégories, 5 jobs, dont le
job 4 « Data Engineer » avec `available=false`.

| Vérification | Résultat | Fichier (`docs/verification/`) |
|---|---|---|
| `mvn test` candidat | 15/15 OK (dont 9 tests Feign mockés) | — |
| `mvn test` candidature | 10/10 OK (404 candidat, 404 job, 409 indisponible, 503) | — |
| `mvn test` job / `mvnw package` gateway | 5/5 OK / OK (1 test) | — |
| `GET /api/candidates/jobs` sur 8081 et via la gateway 8090 | 200, 5 jobs | `w4-candidat-jobs-direct.json`, `w4-candidat-jobs-gateway.json` |
| `GET /api/candidates/jobs/1` sur 8081 et via la gateway | 200, « Java Spring Boot Developer » | `w4-candidat-job-1-*.json` |
| `GET /api/candidates/jobs/9999` | 404 `Job with id 9999 not found` | `w4-candidat-job-9999.json` |
| `POST /api/candidates/1/favorite-jobs/1` puis `/4` | 200 `Job saved as favorite successfully.` | `w4-favori-post-job-*.json` |
| `GET /api/candidates/1/favorite-jobs` | 200 : jobs 1 (disponible) et 4 (non disponible) | `w4-favoris-candidat-1*.json` |
| `POST /api/candidates/1/favorite-jobs/9999` | 404 `Job not found with ID: 9999` | `w4-favori-post-job-9999.json` |
| Candidature valide (candidat 4, job 1, via la gateway) | 201 (id 7) | `w4-candidature-valide.json` |
| Candidature, candidat 999 / job 9999 | 404 / 404 | `w4-candidature-*-inexistant.json` |
| Candidature, job 4 non disponible | 409 `Job 4 is not available` | `w4-candidature-job-indisponible.json` |
| Job arrêté : `GET /api/candidates/jobs` (8081 et gateway), POST favori, POST candidature | 503 partout | `w4-job-arrete-*.json`, `w4-job-arrete-logs.txt` |
| Job redémarré | `GET /api/candidates/jobs` de nouveau 200 | `w4-job-redemarre-candidat-jobs.json` |
| 2 instances candidat, favoris via la gateway | 0, 1, 0, 1 favoris (alternance) | `w4-h2-par-instance.txt` |
| Eureka | candidat ×2, job, candidature, gateway UP | `w4-eureka-apps.json` |

Les réponses texte de candidat (`Job saved as favorite...`, `Job not found with ID...`)
sont enregistrées telles quelles dans les fichiers `.json` correspondants.

---

## Workshop 5 — RabbitMQ

Quand une offre est créée et enregistrée dans MySQL, **job** publie un message texte
`Nouvelle offre disponible : <nom>` dans la queue **`jobQueue`**. **candidat**
consomme ce message et affiche une notification dans sa console. Il n'y a aucun
appel REST entre les deux services pour ce scénario.

RabbitMQ 4.4.1 (Erlang 28) tourne comme service Windows. AMQP est sur `localhost:5672`,
l'interface web sur http://localhost:15672 (`guest` / `guest`).

### Synchrone (Workshop 4) ou asynchrone (Workshop 5)

| | OpenFeign (W4) | RabbitMQ (W5) |
|---|---|---|
| Mode | Synchrone : l'appelant attend la réponse | Asynchrone : le producteur publie et continue |
| Couplage | Le service appelé doit être UP (sinon 503) | Le consommateur peut être arrêté : les messages attendent dans la queue |
| Retour | Réponse immédiate (données, 404, 409...) | Pas de réponse : notification « fire and forget » |
| Exemple | candidat lit les jobs ; candidature vérifie le candidat et le job | job annonce une nouvelle offre à candidat |

### Producteur, queue, consommateur

```
POST /api/jobs ─► JobService.create() ─► MySQL (save)
                        │
                        └─► JobProducer.envoyerNotification()      [job-service, producteur]
                               rabbitTemplate.convertAndSend("jobQueue", message)
                                        │  exchange par défaut ("")
                                        ▼
                               ┌──────────────────┐
                               │ jobQueue durable │   [RabbitMQ :5672]
                               └────────┬─────────┘
                                        ▼
                               JobConsumer.recevoirNotification()   [candidat-service, consommateur]
                               @RabbitListener(queues = "jobQueue") ─► console
```

- **Producteur** (`job-service/.../producer/JobProducer`) : utilise le `RabbitTemplate`
  configuré par Spring Boot. `JobService.create()` l'appelle **après**
  `jobRepository.save(...)`, avec le nom enregistré.
- **Exchange par défaut** : `convertAndSend("jobQueue", msg)` publie sur l'exchange
  sans nom `""`. Tout message y est routé vers la queue dont le nom égale la clé de
  routage. Aucun exchange ni binding n'est à déclarer.
- **Queue** (`candidat-service/.../config/RabbitMQConfig`) : `new Queue("jobQueue", true)`,
  une queue durable déclarée par **candidat**. Elle survit au redémarrage du broker.
  Elle existe encore après l'arrêt de tous les services.
- **Consommateur** (`candidat-service/.../consumer/JobConsumer`) :
  `@RabbitListener(queues = RabbitMQConfig.JOB_QUEUE)` affiche le bloc
  `NOUVELLE NOTIFICATION`. Nous y avons ajouté le port de l'instance qui reçoit
  le message.
- **Non atomique** : `create()` est `@Transactional` et le message part **avant** le
  commit MySQL. Un rollback après l'envoi laisserait une notification pour un job
  non enregistré (le pattern outbox n'est pas traité dans cet atelier). Si RabbitMQ
  est arrêté, `convertAndSend` lève une exception : la création du job échoue
  (rollback, erreur 500).

### Ordre de démarrage

**MySQL → RabbitMQ (service Windows) → eureka-server → candidat** (il déclare
`jobQueue`) **→ job → gateway**. Si job publie alors que `jobQueue` n'existe pas
encore, l'exchange par défaut ne trouve aucune queue. Le message est perdu, sans
erreur côté producteur.

### Mesures (2 décembre 2026)

1. **Notification simple.** `POST :8090/api/jobs` « Développeur Java » via la Gateway
   donne 201.
   - Console job : `Notification envoyée à RabbitMQ : Nouvelle offre disponible : Développeur Java`.
   - Console candidat : bloc `NOUVELLE NOTIFICATION` (`w5-notification.txt`).
   - Avant le test, `jobQueue` avait `consumers = 1` et `messages_ready = 0` (`w5-queue-avant.json`).
2. **Consommateur arrêté.** On arrête candidat (Ctrl+C), puis on crée 2 jobs :
   **`messages_ready = 2`, `consumers = 0`** (`w5-queue-candidat-arrete.json`).
   On redémarre candidat : les 2 notifications s'affichent dès la connexion du
   listener, puis **`messages_ready = 0`, `consumers = 1`**
   (`w5-queue-apres-redemarrage.json`). La queue a servi de tampon : aucune
   notification n'est perdue.
3. **Deux instances = consommateurs concurrents.** Avec candidat 8081 et 8091
   (`consumers = 2`), 4 jobs créés sont reçus par **8081, 8091, 8081, 8091**. RabbitMQ
   répartit les messages à tour de rôle et **chaque message n'est livré qu'une
   fois**. Il ne diffuse pas à toutes les instances. Pour que toutes reçoivent
   chaque message, il faudrait un exchange `fanout` avec une queue par instance
   (`w5-deux-consommateurs.txt`).

### Conséquence sur Actuator et Eureka

Le starter AMQP ajoute un indicateur de santé **`rabbit`** à `/actuator/health` de
job et de candidat. Relevé : `"rabbit": {"status": "UP", "details": {"version": "4.4.1"}}`
(`w5-health-job.json`, `w5-health-candidat.json`).

Si RabbitMQ s'arrête, `rabbit` passe à **DOWN**, donc le statut global aussi (HTTP 503).
Comme `eureka.client.healthcheck.enabled=true`, l'instance passe **DOWN dans Eureka**
au heartbeat suivant. La Gateway et les clients Feign ne l'utilisent plus, même pour
les endpoints REST qui n'ont pas besoin de RabbitMQ. C'est le même mécanisme que la
panne MySQL de l'atelier Actuator. Nous ne l'avons pas déclenché : arrêter le service
Windows RabbitMQ demande les droits administrateur. Si ce comportement est
indésirable, on peut sortir `rabbit` du statut global, par exemple avec
`management.health.rabbit.enabled=false` ou un groupe de santé dédié.

### Tests

- **job** : `JobProducer` est remplacé par un `@MockitoBean`. Deux tests :
  - `createPublishesNotification` vérifie que `create()` appelle
    `envoyerNotification("Nouvelle offre disponible : Java Dev")` ;
  - `invalidJobPublishesNothing` vérifie qu'aucun message ne part en cas de 400 ou 404.
- **candidat** : `src/test/resources/config/application.properties` contient
  `spring.rabbitmq.listener.simple.auto-startup=false`. Le listener ne démarre pas
  et ne vole pas les vrais messages de `jobQueue`. `JobConsumerTest` teste
  l'affichage.
- Tous les tests passent **avec RabbitMQ volontairement injoignable**
  (`-DargLine=-Dspring.rabbitmq.port=5999`) : job 7/7, candidat 16/16,
  candidature 10/10, gateway 1/1. L'indicateur `rabbit` n'est pas appelé par les
  tests : il n'a donc pas été désactivé.

---

## Workshop 6 — Sécurité avec Keycloak

Objectif : n'accepter que les requêtes d'utilisateurs ou d'applications authentifiés,
puis autoriser chaque méthode selon le rôle. Partie A : candidat-service ; partie B :
la Gateway. Un **seul realm**, `JobBoardKeycloack`, sert aux deux parties.

### Notions

- **OAuth2** : protocole d'**autorisation**. Un client obtient d'un serveur d'autorisation
  un **access token**, puis le présente aux API (*resource servers*) dans l'en-tête
  `Authorization: Bearer <jeton>`. L'API n'a jamais le mot de passe de l'utilisateur.
- **OpenID Connect (OIDC)** : couche d'**authentification** au-dessus d'OAuth2. Elle ajoute
  l'ID token, l'endpoint userinfo et la découverte (`/.well-known/openid-configuration`).
- **JWT** : format du jeton émis par Keycloak, en trois parties base64url `en-tête.charge.signature`.
  La charge (claims) est lisible par tous. La signature RS256, faite avec la clé privée du
  realm, en garantit l'intégrité.
- **Keycloak** : serveur d'identité (IAM). Il gère les realms, clients, rôles et utilisateurs, et
  émet et signe les jetons. Il publie ses clés publiques (JWKS).
- **Resource server** : une API qui **valide** les jetons sans en émettre. Ici :
  candidat-service (Servlet) et gateway-service (WebFlux), avec
  `spring-boot-starter-oauth2-resource-server`. Avec Spring Boot 3.5, c'est le nom du starter ;
  celui de l'énoncé, `spring-boot-starter-security-oauth2-resource-server`, est celui de Boot 4.

### Mise en place

| Élément | Choix |
|---|---|
| Keycloak | 26.8.2, zip officiel dans `C:\tools`, mode `start-dev`, **port 8089** (8080 = Oracle), JDK 17 du poste (accepté par Keycloak 26.8.2 : aucun JDK 21 nécessaire) |
| Configuration | scriptée et rejouable : `keycloak\setup-realm.cmd` (kcadm) + `keycloak\clients\*.json` |
| Client `candidat-service` | confidentiel ; Standard flow, Direct access grants, Service accounts ; rôles client `user`, `admin` |
| Client `gateway` | confidentiel ; Standard flow, Service accounts ; URLs `http://localhost:8090` ; compte de service avec `candidat-service/user` |
| Utilisateurs | `ahmed` (`admin` + `user`), `amine` (`user`) ; mots de passe de démo non temporaires |
| Secrets | générés par Keycloak, copiés dans `keycloak\secrets.local.txt` (**ignoré par git**) |

Documentation détaillée : [`keycloak/README.md`](keycloak/README.md). Paramètres Postman :
[`docs/postman-w6.md`](docs/postman-w6.md).

### Les trois flux utilisés

| Flux (grant type) | Qui s'authentifie | Utilisation ici |
|---|---|---|
| **Password Credentials** (*Direct access grants*) | l'utilisateur donne login et mot de passe **au client**, qui les envoie à Keycloak | partie A : jetons d'ahmed et d'amine via le client `candidat-service`. Pratique pour tester, mais déconseillé en production (retiré d'OAuth 2.1) |
| **Client Credentials** (*Service accounts*) | l'**application** seule, avec son `client_id` et son secret, sans utilisateur | partie B : jeton du client `gateway` (`service-account-gateway`), pour les appels de machine à machine |
| **Authorization Code** (*Standard flow*) | l'utilisateur se connecte **sur la page de Keycloak** ; le client reçoit un code, qu'il échange contre le jeton | activé sur les deux clients ; c'est le flux recommandé pour une application web (variante Postman dans `docs/postman-w6.md`) |

### Contenu d'un jeton

Claims décodés (signature et jeton brut non conservés) : `docs/verification/w6-claims-{ahmed,amine,gateway}.json`.

| Claim | ahmed | amine | gateway | Rôle du claim |
|---|---|---|---|---|
| `iss` | `http://localhost:8089/realms/JobBoardKeycloack` | idem | idem | émetteur : comparé à `issuer-uri` |
| `azp` | `candidat-service` | `candidat-service` | `gateway` | client qui a demandé le jeton |
| `exp` − `iat` | 300 s | 300 s | 300 s | durée de validité (défaut du realm) |
| `preferred_username` | `ahmed` | `amine` | `service-account-gateway` | identité |
| `resource_access.candidat-service.roles` | `admin`, `user` | `user` | `user` | **rôles client** utilisés par `@PreAuthorize` |
| `realm_access.roles` | `default-roles-jobboardkeycloack`, `offline_access`, `uma_authorization` | idem | idem | rôles du realm |

Il n'y a pas de claim `aud: candidat-service` : Keycloak n'ajoute une audience que si un
mapper le demande. L'audience n'est donc **pas vérifiée** (voir les limites).

### Partie A — candidat-service

- `config/SecurityConfig` : `@EnableWebSecurity` + `@EnableMethodSecurity`. La configuration
  désactive le CSRF (API sans cookie de session) et passe les sessions en `STATELESS`.
  Sont publics : `/actuator/**` (Eureka lit `/actuator/health`), Swagger (`/swagger-ui/**`,
  `/swagger-ui.html`, `/v3/api-docs/**`) et la console H2 (`frameOptions sameOrigin`). Tout le
  reste demande une authentification, via `oauth2ResourceServer().jwt()` avec un
  `JwtAuthenticationConverter`.
- Propriétés : `issuer-uri` et `jwk-set-uri` du realm (port 8089).
- **Convertisseur de rôles** (`config/KeycloakRoleConverter`). Par défaut, Spring ne lit que
  le claim `scope` et produit des autorités `SCOPE_email`, `SCOPE_profile`... Les rôles Keycloak
  seraient ignorés et `hasRole('admin')` renverrait toujours 403. Le convertisseur lit
  `resource_access.candidat-service.roles`, puis `realm_access.roles`, et produit `ROLE_user` et
  `ROLE_admin`. Les rôles des autres clients, comme `account`, sont ignorés.
- `@PreAuthorize` sur `CandidateController` et `AddressController` :

  | Méthodes | Règle | user (amine) | admin (ahmed) |
  |---|---|---|---|
  | `GET` (candidats, adresses, jobs via Feign, favoris) | `hasAnyRole('user','admin')` | 200 | 200 |
  | `POST` / `PUT` / `DELETE` (y compris ajout de favori, rattachement d'adresse) | `hasRole('admin')` | **403** | 2xx |
  | `GET /api/candidates/instance` | authentifié, sans rôle exigé | 200 | 200 |

- Swagger : schéma de sécurité `bearerAuth` (HTTP bearer JWT). Le bouton **Authorize**
  accepte un access token collé.
- Le consommateur RabbitMQ n'est pas concerné : il lit la queue AMQP, et les messages ne
  passent pas par HTTP ni par Spring Security.

### Partie B — Gateway

- `config/SecurityConfig` (WebFlux) : `@EnableWebFluxSecurity` et un `SecurityWebFilterChain`
  (la Gateway est réactive, le `SecurityFilterChain` Servlet ne s'applique pas). La
  configuration désactive le CSRF ; `/eureka/**` (comme l'énoncé) et `/actuator/**` sont
  publics ; `anyExchange().authenticated()` ; `oauth2ResourceServer().jwt()`. Seule la propriété
  `issuer-uri` est définie : le JWKS est découvert via `/.well-known/openid-configuration`.
- Aucune dépendance `spring-boot-starter-webflux` ni `starter-web` ajoutée : WebFlux vient du
  starter gateway.
- La Gateway vérifie l'**authentification**, pas les rôles. Elle **relaie l'en-tête
  `Authorization` tel quel** : Spring Cloud Gateway ne retire que les en-têtes hop-by-hop, et
  aucun filtre `RemoveRequestHeader` n'est configuré. Vérifié en B4 : amine passe la Gateway,
  puis candidat-service, qui **revalide** le jeton, refuse son POST (403). C'est la **défense
  en profondeur** : un appel direct sur 8081 qui contourne la Gateway est lui aussi contrôlé.
- Le service account de `gateway` reçoit `candidat-service/user`. Sans ce rôle, son jeton
  Client Credentials passerait la Gateway mais serait refusé par candidat (403).
- Les trois profils de routes (default `lb://`, `static`, `java-routes`) fonctionnent à
  l'identique (`w6-gateway-profils.txt`).

### Validation locale des jetons

Le resource server ne contacte pas Keycloak à chaque requête. Au premier jeton reçu, il
télécharge les clés publiques du realm (JWKS) et les **met en cache**. Ensuite, pour chaque
requête, il vérifie localement la signature RS256, `iss` et `exp` (avec une tolérance d'horloge
de 60 s). Un jeton refusé donne une réponse 401 avec l'en-tête
`WWW-Authenticate: Bearer error="invalid_token"`.

Vérifié (`w6-validation-sans-etat.txt`) : avec Keycloak **arrêté**, un jeton obtenu avant
l'arrêt est toujours accepté (200 sur 8081 et via la Gateway), tandis qu'un jeton altéré ou
absent reste refusé (401). Conséquences :
- Keycloak n'est pas un point de passage obligé à chaque appel (performance, résilience) ;
- un jeton émis reste valable jusqu'à son `exp`, même si l'utilisateur est désactivé entre-temps.
  D'où une durée de vie courte (5 min). Pour une révocation immédiate, il faudrait
  l'introspection (`opaque token`), au prix d'un appel à Keycloak par requête.

### Propagation du jeton (OpenFeign) et erreurs distantes

- `FeignAuthInterceptor` (candidat-service et candidature-service) est un `RequestInterceptor`.
  Il copie l'en-tête `Authorization` de la requête entrante (`RequestContextHolder`) dans chaque
  appel Feign sortant. Sans requête HTTP courante (test unitaire, thread du listener RabbitMQ),
  il ne fait rien. Le jeton n'est jamais journalisé.
- Ainsi, une candidature créée via la Gateway avec le jeton d'amine (F1, 201) appelle
  candidat-service **avec le jeton d'amine**, et candidat-service accepte cette lecture.
- **401 / 403 distants** : avant le Workshop 6, toute `FeignException` autre que 404 devenait
  503. Désormais, `FeignException.Unauthorized` et `FeignException.Forbidden` sont renvoyées
  **telles quelles** (401 / 403, avec un message clair : `RemoteAccessDeniedException` dans
  candidature, handlers dédiés dans candidat). Le **503 reste réservé** aux services injoignables,
  absents d'Eureka ou en erreur 5xx. Vérifié en F2 : `POST :8085/api/applications` sans jeton
  donne **401** (refus de candidat relayé), et non 503.

### Tests (sans Keycloak démarré)

| Projet | Tests | Contenu Workshop 6 |
|---|---|---|
| candidat | 26/26 | `@MockitoBean JwtDecoder` ; `jwt()` de spring-security-test avec `ROLE_user` / `ROLE_admin` (`SecurityTestSupport`) ; `CandidatSecurityTest` : 401 sans jeton, GET 200 en user, POST/PUT/DELETE/favori 403 en user, 201/204 en admin, `/actuator/health` et `/v3/api-docs` publics, jeton sans rôle → 403 mais `/instance` 200 ; `KeycloakRoleConverterTest` (jeton factice avec `resource_access`) ; 401/403 de job non transformés en 503 |
| gateway | 3/3 | `ReactiveJwtDecoder` mocké ; `WebTestClient` : 401 sans jeton (`WWW-Authenticate: Bearer`), `/actuator/**` public |
| candidature | 15/15 | `FeignAuthInterceptorTest` (copie l'en-tête s'il existe, ne fait rien sinon ou hors requête) ; 401 et 403 distants relayés, pas 503 |
| job | 7/7 | inchangé |

### Vérifications Workshop 6 (8 décembre 2026)

Avec Keycloak 8089, eureka, candidat 8081, job 8082, candidature 8085, gateway 8090, MySQL
et RabbitMQ. Les requêtes ont été faites avec curl, corps JSON lus depuis des fichiers UTF-8.
Seuls les codes HTTP et les claims décodés sont conservés (aucun jeton ni secret) dans
[`docs/verification/`](docs/verification/).

| # | Requête | Attendu | Obtenu | Fichier |
|---|---|---|---|---|
| A1 | `GET :8081/api/candidates` sans jeton | 401 | **401** | `w6-partie-a.txt` |
| A2 | idem, jeton amine (user) | 200 | **200** (4 candidats) | 〃 |
| A3 | `POST :8081/api/candidates`, jeton amine | 403 | **403** | 〃 |
| A4 / A5 | POST puis DELETE du même candidat, jeton ahmed (admin) | 201 / 2xx | **201 / 204** | 〃 |
| A6 | `GET :8081/actuator/health` sans jeton | 200 | **200** | 〃 |
| A7 | jeton altéré (un caractère de la signature modifié) | 401 | **401** `Invalid signature` | 〃 |
| B1 | `GET :8090/api/candidates` sans jeton | 401 | **401** | `w6-partie-b.txt` |
| B2 | idem, jeton Client Credentials `gateway` | 200 | **200** | 〃 |
| B3 | `GET :8090/api/jobs`, jeton amine | 200 | **200** | 〃 |
| B4 | `POST :8090/api/candidates`, jeton amine | 403 (refus de candidat) | **403** | 〃 |
| F1 | `POST :8090/api/applications`, jeton amine | 201 | **201** (puis supprimée : 204) | `w6-feign.txt` |
| F2 | `POST :8085/api/applications` direct, sans jeton | 401, pas 503 | **401** | 〃 |
| S | Keycloak arrêté, jetons déjà obtenus, sur 8081 et via la Gateway | 200 | **200** ; jeton altéré / absent : 401 | `w6-validation-sans-etat.txt` |
| E | Registre Eureka | tout UP | CANDIDAT, JOB, CANDIDATURE, GATEWAY **UP** | `w6-eureka-apps.json`, `w6-eureka-rabbitmq.txt` |
| R | `POST :8090/api/jobs` avec jeton (ahmed) | 201 + notification | **201**, `NOUVELLE NOTIFICATION` dans la console de candidat ; sans jeton : 401 | `w6-eureka-rabbitmq.txt` |
| P | Profils `static` et `java-routes` de la Gateway | mêmes codes | 401 / 200 / 200 / 403 | `w6-gateway-profils.txt` |

### Limites et pistes d'amélioration

- **Services non sécurisés eux-mêmes** : job, candidature, meeting et notification n'exigent
  pas de jeton. Ils sont protégés **uniquement par la Gateway**, et un appel direct sur leur port
  la contourne. Par exemple, F2 atteint candidature sans jeton : c'est candidat qui refuse ensuite.
  Piste : en faire aussi des resource servers (même configuration que candidat), ou les rendre
  inaccessibles hors du réseau interne.
- **Audience non vérifiée** : tout jeton valide du realm est accepté, quel que soit le client
  qui l'a demandé. Piste : un *audience mapper* dans Keycloak et un validateur `aud` côté Spring.
- **Rôles appliqués par candidat seulement** : la Gateway ne contrôle que l'authentification.
- **Secrets et mots de passe de démo** (`admin`/`admin`, `ahmed123`, `amine123`), Keycloak en
  `start-dev` (HTTP, base H2). Les jetons circulent en clair. En production, il faudrait HTTPS, une
  base externe, `kc.bat start` et des secrets dans un coffre.
- **Password Credentials** : utilisé ici pour les tests, il est à proscrire en production
  (Authorization Code + PKCE).
- **Pas de révocation immédiate** : voir *Validation locale des jetons*.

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

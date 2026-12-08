# gateway-service

**API Gateway** de la plateforme : le point d'entrée unique (http://localhost:8090)
vers tous les microservices. Pour chaque requête, la Gateway cherche la route dont
le chemin correspond, choisit une instance du service visé, puis lui transmet la
requête. Les clients n'ont donc plus besoin de connaître les ports de chaque service.

| Élément | Valeur |
|---|---|
| Technologie | Spring Boot 3.5.6, Spring Cloud 2025.0.0, **Spring Cloud Gateway Server WebFlux** (réactif, Netty) |
| Port | **8090** (le 8085 de l'énoncé est pris par candidature-service, le 8080 par le listener Oracle `TNSLSNR.EXE` du poste) |
| Nom Eureka | `gateway` (affiché `GATEWAY`) |
| Dépendances | `spring-cloud-starter-gateway-server-webflux`, `spring-cloud-starter-netflix-eureka-client`, `spring-boot-starter-actuator` |

Différences avec l'énoncé :

- `spring-cloud-starter-gateway` est déprécié : on utilise
  `spring-cloud-starter-gateway-server-webflux`, avec le préfixe de propriétés
  `spring.cloud.gateway.server.webflux.routes[...]` (au lieu de `spring.cloud.gateway.routes[...]`) ;
- `@EnableEurekaClient` n'existe plus : la classe main porte `@EnableDiscoveryClient` ;
- pas de `spring-boot-starter-web` : la Gateway est une application réactive ;
- endpoint Actuator `gateway` : désactivé par défaut depuis Spring Cloud Gateway 4.3,
  activé ici en lecture seule (`management.endpoint.gateway.access=read-only`).

> Port : 8090. Le 8080 habituel est occupé sur le poste par le listener Oracle
> (`TNSLSNR.EXE`). Les vérifications du Workshop 3 ont déjà été faites sur 8090.

## Routes

Les chemins sont ceux des contrôleurs des services. Ils sont transmis tels quels,
sans réécriture : `GET :8090/api/jobs` → `GET <instance job>/api/jobs`.

| Route (id) | Chemins | Dynamique (lb://) | Statique |
|---|---|---|---|
| `candidat` | `/api/candidates/**`, `/api/addresses/**` | `lb://candidat` | `http://localhost:8081` |
| `job` | `/api/jobs/**`, `/api/categories/**` | `lb://job` | `http://localhost:8082` |
| `candidature` | `/api/applications/**` | `lb://candidature` | `http://localhost:8085` |
| `meeting` | `/api/meetings/**` | `lb://meeting` | `http://localhost:8083` |
| `notification` | `/api/notifications/**` | `lb://notification` | `http://localhost:8084` |

## Trois modes de configuration (un seul actif à la fois)

| Profil | Où sont les routes | Type |
|---|---|---|
| *(aucun)* → profil `default` | `application-default.properties` | **Dynamique, méthode 2** (properties, `lb://`) |
| `static` | `application-static.properties` | **Statique** (`http://localhost:PORT`, sans Eureka) |
| `java-routes` | `config/GatewayRoutesConfig` (`@Profile("java-routes")`, `@Bean RouteLocator`) | **Dynamique, méthode 1** (classe Java, `lb://`) |

Pourquoi `application-default.properties` : Spring Boot active le profil
`default` **uniquement quand aucun autre profil n'est demandé**. Les routes `lb://`
par défaut s'y trouvent, donc elles disparaissent d'elles-mêmes dès qu'on lance
`static` ou `java-routes`. On n'a ni doublon, ni propriété à vider, ni condition à
écrire. Le fichier `application.properties` ne contient que la configuration commune
(port, Eureka, Actuator, logs).

## Load balancing

- Par défaut, toutes les routes `lb://` utilisent le **Round Robin**
  (`RoundRobinLoadBalancer` de Spring Cloud LoadBalancer).
- `app.lb.candidat-random=true` applique le **Random** au **seul** service `candidat` :
  - `CandidatLoadBalancerConfig` : `@Configuration`, `@ConditionalOnProperty` et
    `@LoadBalancerClient(name = "candidat", configuration = RandomLoadBalancerConfig.class)` ;
  - `RandomLoadBalancerConfig` : **sans** `@Configuration`, pour que le scan ne la
    rende pas globale. Elle définit un `@Bean ReactorLoadBalancer<ServiceInstance>`
    qui renvoie un `RandomLoadBalancer`.
- Pour voir quelle instance répond : `GET :8090/api/candidates/instance` renvoie le
  port de l'instance candidat. Dans la console, la ligne
  `ReactiveLoadBalancerClientFilter : LoadBalancerClientFilter url chosen: http://IP:PORT/...`
  indique aussi l'instance choisie.

## Logs de routage

```properties
logging.level.org.springframework.cloud.gateway=DEBUG
logging.level.reactor.netty.http.client=DEBUG
logging.level.org.springframework.cloud.gateway.filter.ReactiveLoadBalancerClientFilter=TRACE
logging.level.org.springframework.cloud.loadbalancer=DEBUG
```

## Lancement

Prérequis : eureka-server démarré, puis les services à joindre.

```powershell
cd gateway-service
.\mvnw spring-boot:run                                                             # dynamique (properties)
.\mvnw spring-boot:run "-Dspring-boot.run.arguments=--spring.profiles.active=static"       # statique
.\mvnw spring-boot:run "-Dspring-boot.run.arguments=--spring.profiles.active=java-routes"  # dynamique (Java)
.\mvnw spring-boot:run "-Dspring-boot.run.arguments=--app.lb.candidat-random=true"         # Random pour candidat
# ou après .\mvnw clean package :
java -jar target\gateway-service-0.0.1-SNAPSHOT.jar --app.lb.candidat-random=true
```

Deuxième instance de candidat (pour observer la répartition) :

```powershell
cd candidat-service; mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8091"
```

## Tester

- http://localhost:8090/api/candidates, /api/jobs, /api/applications,
  /api/meetings/hello, /api/notifications/hello
- http://localhost:8090/api/candidates/instance : port de l'instance candidat qui a répondu
- http://localhost:8090/actuator/gateway/routes : routes chargées
- http://localhost:8090/actuator/health

## Sécurité (Workshop 6)

La Gateway est un resource server réactif (`config/SecurityConfig`, `SecurityWebFilterChain`) :
sans jeton Keycloak valide, elle répond 401 sur toutes les routes, sauf `/eureka/**` et `/actuator/**`.
Elle relaie l'en-tête `Authorization` aux services : candidat-service revalide le jeton et
applique les rôles. Les trois profils de routes sont concernés de la même façon.
Détails : README racine, section Workshop 6.

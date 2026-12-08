# Workshop 6 — paramètres Postman

Les secrets clients ne figurent pas ici : ils sont dans `keycloak\secrets.local.txt`
(généré par `keycloak\setup-realm.cmd`, ignoré par git) ou dans la console Keycloak
(**Clients → *client* → Credentials**).

Valeurs communes :

| Champ Postman | Valeur |
|---|---|
| Access Token URL | `http://localhost:8089/realms/JobBoardKeycloack/protocol/openid-connect/token` |
| Client Authentication | *Send as Basic Auth header* (ou *Send client credentials in body*, les deux fonctionnent) |

Dans Postman : onglet **Authorization** de la requête (ou de la collection) → **Type : OAuth 2.0**
→ *Configure New Token* → **Get New Access Token** → **Use Token**. Postman ajoute alors
`Authorization: Bearer <jeton>` à la requête. Le jeton expire au bout de 5 minutes.

## Partie A — candidat-service (direct, port 8081)

### Jeton d'ahmed (rôles admin + user) — Password Credentials

| Champ | Valeur |
|---|---|
| Grant Type | **Password Credentials** |
| Access Token URL | `http://localhost:8089/realms/JobBoardKeycloack/protocol/openid-connect/token` |
| Client ID | `candidat-service` |
| Client Secret | *(candidat-service.client_secret dans secrets.local.txt)* |
| Username | `ahmed` |
| Password | `ahmed123` |
| Scope | *(vide)* ou `openid` |

Même chose avec `amine` / `amine123` pour un utilisateur de rôle `user` seulement.

### Requêtes à tester

| # | Requête | Authorization | Attendu |
|---|---|---|---|
| A1 | `GET http://localhost:8081/api/candidates` | *No Auth* | **401** |
| A2 | `GET http://localhost:8081/api/candidates` | jeton ahmed | **200** |
| A3 | `GET http://localhost:8081/api/candidates` | jeton amine | **200** |
| A4 | `POST http://localhost:8081/api/candidates`, Body *raw JSON* : `{"firstname":"Postman","lastname":"Test","email":"postman.test@example.com"}` | jeton amine | **403** |
| A5 | même POST | jeton ahmed | **201** (noter l'`id`) |
| A6 | `DELETE http://localhost:8081/api/candidates/{id}` | jeton ahmed | **204** |
| A7 | `GET http://localhost:8081/actuator/health` | *No Auth* | **200** |

Swagger : http://localhost:8081/swagger-ui.html → bouton **Authorize** → coller l'access
token seul (sans le mot `Bearer`).

## Partie B — via la Gateway (port 8090)

### Jeton du client gateway — Client Credentials

| Champ | Valeur |
|---|---|
| Grant Type | **Client Credentials** |
| Access Token URL | `http://localhost:8089/realms/JobBoardKeycloack/protocol/openid-connect/token` |
| Client ID | `gateway` |
| Client Secret | *(gateway.client_secret dans secrets.local.txt)* |
| Scope | *(vide)* |

Aucun utilisateur : le jeton représente l'application `gateway` elle-même (compte de
service `service-account-gateway`, qui a le rôle `candidat-service/user`).

### Requêtes à tester

| # | Requête | Authorization | Attendu |
|---|---|---|---|
| B1 | `GET http://localhost:8090/api/candidates` | *No Auth* | **401** (refus de la Gateway) |
| B2 | `GET http://localhost:8090/api/candidates` | jeton gateway | **200** |
| B3 | `GET http://localhost:8090/api/jobs` | jeton amine (partie A) | **200** |
| B4 | `POST http://localhost:8090/api/candidates` (même corps que A4) | jeton amine | **403** (refus de candidat-service, relayé) |

### Variante Authorization Code (Standard flow, navigateur)

| Champ | Valeur |
|---|---|
| Grant Type | **Authorization Code** |
| Callback URL | `http://localhost:8090/` (cocher *Authorize using browser* si on préfère le callback Postman, et ajouter alors `https://oauth.pstmn.io/v1/callback` aux *Valid redirect URIs* du client) |
| Auth URL | `http://localhost:8089/realms/JobBoardKeycloack/protocol/openid-connect/auth` |
| Access Token URL | `http://localhost:8089/realms/JobBoardKeycloack/protocol/openid-connect/token` |
| Client ID / Secret | `gateway` / *(secret)* |

Postman ouvre la page de connexion Keycloak ; on s'y connecte avec `ahmed` ou `amine`.

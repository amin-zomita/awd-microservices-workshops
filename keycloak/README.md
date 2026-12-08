# Keycloak — Workshop 6

Serveur d'identité OAuth2 / OpenID Connect utilisé par `candidat-service` (partie A)
et `gateway-service` (partie B). Un seul realm sert aux deux parties :
**`JobBoardKeycloack`** (orthographe de l'énoncé).

| Élément | Valeur |
|---|---|
| Version | Keycloak **26.8.2** (zip officiel, SHA-1 vérifié) |
| Emplacement | `C:\tools\keycloak-26.8.2` (hors dépôt) |
| JDK | le Temurin **17** du poste : Keycloak 26.8.2 démarre avec (testé), aucun JDK 21 n'a été nécessaire |
| Port | **8089** (8080 est pris par le listener Oracle, 8090 par la Gateway) |
| Mode | `start-dev` : HTTP, base H2 locale dans `C:\tools\keycloak-26.8.2\data` |
| Console | http://localhost:8089/admin — `admin` / `admin` (démo) |

## Installation (déjà faite sur ce poste)

1. Télécharger `keycloak-26.8.2.zip` depuis
   https://github.com/keycloak/keycloak/releases/tag/26.8.2 (et le `.sha1` pour vérifier).
2. Extraire dans `C:\tools` → `C:\tools\keycloak-26.8.2\bin\kc.bat`.

Aucun droit administrateur n'est nécessaire, et Docker n'est pas utilisé (absent du poste).

## Démarrage

```powershell
keycloak\start-keycloak.cmd
```

Le script définit `KC_BOOTSTRAP_ADMIN_USERNAME=admin` et `KC_BOOTSTRAP_ADMIN_PASSWORD=admin`,
puis lance `bin\kc.bat start-dev --http-port=8089`. Prêt quand la console affiche
`Listening on: http://localhost:8089`. Le compte admin n'est créé qu'au **premier**
démarrage (il est ensuite stocké dans la base H2 de Keycloak). Arrêt : `Ctrl+C`.

Si une future version refuse Java 17, installer un JDK 21 (zip Temurin) dans `C:\tools`
et décommenter la ligne `set "JAVA_HOME=..."` du script : elle ne vaut que pour Keycloak,
les microservices restent en Java 17.

## Configuration du realm : `setup-realm.cmd`

Keycloak démarré, lancer :

```powershell
keycloak\setup-realm.cmd
```

Le script utilise `kcadm.bat` (CLI d'administration). On peut le relancer : ce qui existe
déjà est mis à jour, jamais dupliqué.

| Étape | Résultat |
|---|---|
| Realm | `JobBoardKeycloack` activé |
| Client `candidat-service` | confidentiel (*Client authentication* ON), *Standard flow* ON, *Direct access grants* ON, *Service accounts roles* ON, redirect `http://localhost:8081/*` — définition : `clients/candidat-service.json` |
| Rôles client | `candidat-service` → `user`, `admin` |
| Client `gateway` | confidentiel, *Standard flow* ON, *Service accounts roles* ON, Root / Home / Admin URL `http://localhost:8090` — définition : `clients/gateway.json` |
| Compte de service de `gateway` | reçoit `candidat-service/user` : sans ce rôle, candidat-service (qui revalide le jeton relayé par la Gateway) répondrait 403 |
| Utilisateur `ahmed` | Ahmed Ben Ali, email vérifié, rôles `candidat-service/admin` + `user`, mot de passe `ahmed123` |
| Utilisateur `amine` | Amine Ben Salah, email vérifié, rôle `candidat-service/user`, mot de passe `amine123` |
| Secrets | écrits dans `keycloak\secrets.local.txt` |

Les mots de passe sont **non temporaires** et ce sont des **valeurs de démonstration uniquement**.
Le jeton `kcadm` de la session admin est stocké hors du dépôt (`%USERPROFILE%\.keycloak\kcadm.config`).

## Secrets clients

Keycloak génère le secret de chaque client confidentiel. Le script le copie dans
`keycloak\secrets.local.txt`, **ignoré par git** (`.gitignore`) : aucun secret n'est commité.

Dans la console : **realm JobBoardKeycloack → Clients → `candidat-service` (ou `gateway`)
→ onglet Credentials → Client Secret** (bouton copier ; *Regenerate* en crée un nouveau,
il faut alors relancer `setup-realm.cmd` pour mettre à jour le fichier local).

## Endpoints utiles

Console : **Realm settings → onglet General → Endpoints → OpenID Endpoint Configuration**,
c'est-à-dire http://localhost:8089/realms/JobBoardKeycloack/.well-known/openid-configuration

| Endpoint | URL |
|---|---|
| `issuer` | `http://localhost:8089/realms/JobBoardKeycloack` |
| `token_endpoint` | `http://localhost:8089/realms/JobBoardKeycloack/protocol/openid-connect/token` |
| `authorization_endpoint` | `http://localhost:8089/realms/JobBoardKeycloack/protocol/openid-connect/auth` |
| `jwks_uri` (clés publiques) | `http://localhost:8089/realms/JobBoardKeycloack/protocol/openid-connect/certs` |

Les jetons doivent être demandés sur `localhost:8089` (et non `127.0.0.1`) : le claim `iss`
doit correspondre exactement à l'`issuer-uri` configuré dans les services.

Obtenir un jeton en ligne de commande (secret lu dans `secrets.local.txt`) :

```powershell
curl.exe -s -X POST http://localhost:8089/realms/JobBoardKeycloack/protocol/openid-connect/token `
  -d grant_type=password -d client_id=candidat-service -d client_secret=<secret> `
  -d username=ahmed -d password=ahmed123
```

Durée de vie de l'access token : 5 minutes (valeur par défaut du realm).

Paramètres Postman : [`docs/postman-w6.md`](../docs/postman-w6.md).

# meeting-service

Microservice **Node.js** (Express) qui s'enregistre auprès du serveur **Eureka**
(`http://localhost:8761`) sous le nom `MEETING`, aux côtés des services Java
`CANDIDAT` et `JOB`. Il illustre qu'Eureka n'est pas réservé à Spring : tout
service parlant son API REST peut s'y inscrire (ici via `eureka-js-client`).

## Lancement

Prérequis : Node.js et le serveur Eureka démarré.

```bash
npm install
npm start
```

Le service écoute sur le port **8083** et apparaît dans le tableau de bord
Eureka après quelques secondes. `Ctrl+C` le désinscrit proprement d'Eureka.

## Deuxième instance (PowerShell)

Dans un autre terminal :

```powershell
$env:PORT=8093; npm start
```

Le tableau de bord Eureka affiche alors deux instances de `MEETING`
(`localhost:meeting:8083` et `localhost:meeting:8093`).

## Tester

- Service : <http://localhost:8083/api/meetings/hello>
- Santé : <http://localhost:8083/health> → `{"status":"UP"}`
- Informations : <http://localhost:8083/info> → nom, version, description (lus depuis `package.json`)
- Registre Eureka : <http://localhost:8761/eureka/apps/MEETING>
- Tableau de bord : <http://localhost:8761>

## Santé et informations (atelier Actuator)

Un service Node.js n'a pas Spring Boot Actuator : on expose donc à la main
deux routes équivalentes.

| Route | Réponse | Équivalent Spring |
|---|---|---|
| `GET /health` | `200 {"status":"UP"}` | `/actuator/health` |
| `GET /info` | `{"name", "version", "description"}` depuis `package.json` | `/actuator/info` |

Ces URL sont déclarées dans la configuration `eureka-js-client` :
`healthCheckUrl` (`http://localhost:<PORT>/health`) et `statusPageUrl`
(`http://localhost:<PORT>/info`, lien cliquable du tableau de bord Eureka).
Elles sont visibles dans <http://localhost:8761/eureka/apps/MEETING>.

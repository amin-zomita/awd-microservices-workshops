# notification-service

Microservice Python (FastAPI) de l'atelier Eureka. Au démarrage, il s'inscrit
dans le serveur Eureka (`http://localhost:8761`) sous le nom `NOTIFICATION`.
À l'arrêt, il se désinscrit.

## Installation (PowerShell)

```powershell
py -3.14 -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
```

## Lancement

```powershell
python main.py                     # instance 1, port 8084
```

Deuxième instance (dans un autre terminal, venv activé) :

```powershell
$env:PORT=8094; python main.py     # instance 2, port 8094
```

## Test

- Endpoint : http://localhost:8084/api/notifications/hello
- Santé : http://localhost:8084/health → `{"status":"UP"}`
- Informations : http://localhost:8084/info → nom, version, description
- Documentation Swagger : http://localhost:8084/docs
- Registre Eureka : http://localhost:8761 (application `NOTIFICATION`)

## Santé et informations (atelier Actuator)

FastAPI n'a pas d'Actuator : deux routes équivalentes sont ajoutées dans `main.py`.

| Route | Réponse | Équivalent Spring |
|---|---|---|
| `GET /health` | `200 {"status":"UP"}` | `/actuator/health` |
| `GET /info` | `{"name", "version": "1.0.0", "description"}` (constantes `APP_*` en haut de `main.py`) | `/actuator/info` |

Ces URL sont transmises à Eureka par `eureka_client.init_async` :
`health_check_url` (`http://localhost:<PORT>/health`) et `status_page_url`
(`http://localhost:<PORT>/info`). Vérification : http://localhost:8761/eureka/apps/NOTIFICATION

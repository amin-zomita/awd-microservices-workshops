"""Microservice "notification-service" (Python / FastAPI) enregistré auprès d'Eureka."""

import os
from contextlib import asynccontextmanager

import uvicorn
from fastapi import FastAPI
from py_eureka_client import eureka_client

# Informations du service, exposées par la route /info
# (équivalent de info.app.* / /actuator/info côté Spring).
APP_NAME = "notification-service"
APP_VERSION = "1.0.0"
APP_DESCRIPTION = "Microservice Python (FastAPI) d'envoi de notifications, enregistré auprès du serveur Eureka"

# Port d'écoute : 8084 par défaut, surchargeable via la variable d'environnement PORT
# (permet de lancer une deuxième instance, par exemple sur 8094).
PORT = int(os.getenv("PORT", "8084"))

# Adresse du serveur Eureka (registre des services).
EUREKA_SERVER = "http://localhost:8761/eureka"


@asynccontextmanager
async def lifespan(app: FastAPI):
    # --- Démarrage : inscription du service dans Eureka ---
    # L'instance_id contient le port pour que plusieurs instances
    # du même service puissent coexister dans le registre.
    await eureka_client.init_async(
        eureka_server=EUREKA_SERVER,
        app_name="NOTIFICATION",
        instance_id=f"localhost:notification:{PORT}",
        instance_host="localhost",
        instance_ip="127.0.0.1",
        instance_port=PORT,
        # URL de santé publiée dans le registre Eureka.
        health_check_url=f"http://localhost:{PORT}/health",
        # Lien affiché dans le tableau de bord Eureka pour cette instance.
        status_page_url=f"http://localhost:{PORT}/info",
    )
    yield
    # --- Arrêt : désinscription propre du registre Eureka ---
    await eureka_client.stop_async()


# Application FastAPI ; le lifespan gère l'inscription / désinscription Eureka.
app = FastAPI(title="Notification Service", lifespan=lifespan)


@app.get("/api/notifications/hello")
async def hello():
    # Point de test : indique quel service et quelle instance (port) répond.
    return {
        "service": "NOTIFICATION",
        "message": "Hello from Notification (Python)",
        "port": PORT,
    }



@app.get("/health")
async def health():
    # Santé de l'instance (équivalent de /actuator/health côté Spring).
    return {"status": "UP"}


@app.get("/info")
async def info():
    # Informations sur le service (équivalent de /actuator/info côté Spring).
    return {"name": APP_NAME, "version": APP_VERSION, "description": APP_DESCRIPTION}


if __name__ == "__main__":
    # Lancement direct : python main.py
    uvicorn.run(app, host="0.0.0.0", port=PORT)

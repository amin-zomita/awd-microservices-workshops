// =============================================================================
// meeting-service : microservice Node.js enregistré auprès d'Eureka
// -----------------------------------------------------------------------------
// Ce service expose une petite API REST avec Express et s'inscrit dans le
// registre Eureka (serveur Spring sur http://localhost:8761), au même titre
// que les services Java CANDIDAT et JOB. Il devient ainsi découvrable par les
// autres microservices sous le nom "MEETING".
// =============================================================================

const express = require('express');
const { Eureka } = require('eureka-js-client');

// -----------------------------------------------------------------------------
// 1. Configuration
// -----------------------------------------------------------------------------
// Le port peut être surchargé par la variable d'environnement PORT, ce qui
// permet de lancer plusieurs instances du même service (ex. 8083 et 8093).
const PORT = process.env.PORT || 8083;

// Métadonnées du service (nom, version, description) lues depuis package.json :
// une seule source de vérité, exposée par la route /info.
const { name, version, description } = require('./package.json');

// -----------------------------------------------------------------------------
// 2. Application Express et routes REST
// -----------------------------------------------------------------------------
const app = express();

// Route de test : renvoie l'identité du service et le port de l'instance.
// Le port permet de vérifier quelle instance a répondu (utile pour observer
// la répartition de charge quand plusieurs instances sont enregistrées).
app.get('/api/meetings/hello', (req, res) => {
  res.json({
    service: 'MEETING',
    message: 'Hello from Meeting (Node.js)',
    port: PORT
  });
});

// Santé de l'instance (équivalent de /actuator/health côté Spring) :
// Eureka appelle cette URL (healthCheckUrl) pour connaître l'état du service.
app.get('/health', (req, res) => {
  res.status(200).json({ status: 'UP' });
});

// Informations sur le service (équivalent de /actuator/info côté Spring),
// lues depuis package.json ; c'est la page de statut affichée par Eureka.
app.get('/info', (req, res) => {
  res.json({ name, version, description });
});

// -----------------------------------------------------------------------------
// 3. Client Eureka
// -----------------------------------------------------------------------------
// Le client décrit l'instance au serveur Eureka (bloc "instance") et indique
// où joindre le registre (bloc "eureka"). Il envoie ensuite automatiquement
// des heartbeats pour signaler que l'instance est toujours vivante.
const client = new Eureka({
  instance: {
    // Nom logique du service dans le registre (affiché en majuscules).
    app: 'MEETING',
    // Identifiant unique de l'instance : inclut le port pour distinguer
    // plusieurs instances du même service sur la même machine.
    instanceId: 'localhost:meeting:' + PORT,
    hostName: 'localhost',
    ipAddr: '127.0.0.1',
    // Format attendu par Eureka : "$" = numéro de port, "@enabled" = actif.
    port: {
      $: PORT,
      '@enabled': true
    },
    // Adresse virtuelle utilisée par les clients pour découvrir le service.
    vipAddress: 'meeting',
    // URL de santé publiée dans le registre (consultée par Eureka / les clients).
    healthCheckUrl: 'http://localhost:' + PORT + '/health',
    // Lien affiché dans le tableau de bord Eureka pour cette instance.
    statusPageUrl: 'http://localhost:' + PORT + '/info',
    // Informations de data center obligatoires ; "MyOwn" = hors cloud AWS.
    dataCenterInfo: {
      '@class': 'com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo',
      name: 'MyOwn'
    }
  },
  eureka: {
    // Coordonnées du serveur Eureka (Spring Cloud Netflix).
    host: 'localhost',
    port: 8761,
    // Chemin de l'API REST d'Eureka côté Spring.
    servicePath: '/eureka/apps/'
  }
});

// -----------------------------------------------------------------------------
// 4. Démarrage : serveur HTTP d'abord, inscription Eureka ensuite
// -----------------------------------------------------------------------------
// On attend que le serveur Express soit à l'écoute avant de s'inscrire :
// ainsi, Eureka ne référence jamais une instance incapable de répondre.
const server = app.listen(PORT, () => {
  console.log(`[MEETING] Serveur Express à l'écoute sur http://localhost:${PORT}`);
  console.log(`[MEETING] Test : http://localhost:${PORT}/api/meetings/hello`);

  client.start((error) => {
    if (error) {
      console.error('[EUREKA] Échec de l\'inscription auprès d\'Eureka :', error.message || error);
      console.error('[EUREKA] Vérifiez que le serveur Eureka tourne sur http://localhost:8761');
      return;
    }
    console.log('[EUREKA] Instance "MEETING" (localhost:meeting:' + PORT + ') inscrite auprès d\'Eureka');
  });
});

// Erreur au démarrage du serveur HTTP (ex. port déjà utilisé).
server.on('error', (error) => {
  if (error.code === 'EADDRINUSE') {
    console.error(`[MEETING] Le port ${PORT} est déjà utilisé. Lancez avec un autre port, ex. : $env:PORT=8093; npm start`);
  } else {
    console.error('[MEETING] Erreur du serveur HTTP :', error.message);
  }
  process.exit(1);
});

// -----------------------------------------------------------------------------
// 5. Arrêt propre : désinscription d'Eureka avant de quitter
// -----------------------------------------------------------------------------
// Sans désinscription, Eureka garderait l'instance dans le registre jusqu'à
// expiration du bail (~90 s), et des clients pourraient tenter de l'appeler.
let stopping = false;

function shutdown(signal) {
  if (stopping) return; // évite un double arrêt si plusieurs signaux arrivent
  stopping = true;
  console.log(`[MEETING] Signal ${signal} reçu : désinscription d'Eureka...`);

  client.stop((error) => {
    if (error) {
      console.error('[EUREKA] Erreur lors de la désinscription :', error.message || error);
    } else {
      console.log('[EUREKA] Instance désinscrite d\'Eureka');
    }
    server.close(() => {
      console.log('[MEETING] Serveur arrêté');
      process.exit(0);
    });
  });

  // Filet de sécurité : si la désinscription bloque, on force l'arrêt.
  setTimeout(() => process.exit(0), 5000).unref();
}

process.on('SIGINT', () => shutdown('SIGINT'));   // Ctrl+C dans le terminal
process.on('SIGTERM', () => shutdown('SIGTERM')); // arrêt demandé par le système

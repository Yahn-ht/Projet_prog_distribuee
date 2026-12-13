# Projet de programmation distribuée – Mini e-commerce

Application e-commerce découpée en **microservices Spring Boot** qui communiquent en **REST**, en **gRPC** et par **événements Redis**. Elle sera déployée dans **Kubernetes** (minikube).

Projet en binôme, Master MLSD, rendu le 27/12/2026.

| Document | Contenu |
|---|---|
| [PLAN_SPRINTS.md](PLAN_SPRINTS.md) | Sujet, architecture, calendrier, organisation |
| [TASKS.md](TASKS.md) | **Liste des tâches : qui fait quoi, dans quel ordre** |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Conventions de commits, de branches et de PR |

## Architecture

| Service | Port local | Rôle | État |
|---|---|---|---|
| `product-service` | 8081 | Catalogue et stock (REST, plus tard serveur gRPC sur 9090) | ✅ REST |
| `order-service` | 8082 | Commandes (REST, plus tard client gRPC et publication Redis) | ✅ squelette |
| `notification-service` | 8083 | Abonné aux événements Redis, affiche les notifications | à faire |

```
Client ──► Ingress ──► product-service ◄──gRPC── order-service ──Redis──► notification-service
```
Schéma détaillé dans [PLAN_SPRINTS.md](PLAN_SPRINTS.md#2-architecture).

## Prérequis

- **JDK 17 ou plus récent** (`java -version`). Gradle n'est pas nécessaire : chaque service a son wrapper `gradlew`.
- **Docker Desktop**, pour Redis, PostgreSQL et docker-compose (à partir du Sprint 2).
- **minikube et kubectl**, pour le Sprint 4 (voir T4.1 dans [TASKS.md](TASKS.md)).

## Lancer les services en local

Chaque service est un projet Gradle indépendant, avec une base H2 en mémoire : il n'y a rien d'autre à installer.

```bash
# Terminal 1
cd product-service
./gradlew bootRun          # Windows (PowerShell / cmd) : .\gradlew.bat bootRun

# Terminal 2
cd order-service
./gradlew bootRun
```

Lancer les tests d'un service : `./gradlew test` dans son dossier.

> La console H2 est accessible sur `http://localhost:8081/h2-console` (JDBC URL `jdbc:h2:mem:productdb`, utilisateur `sa`, sans mot de passe). Pour order-service : port 8082, base `orderdb`.

## API

### product-service (http://localhost:8081)

| Méthode | URL | Description | Réponses |
|---|---|---|---|
| GET | `/api/products` | Liste des produits (3 produits de démo au démarrage) | 200 |
| GET | `/api/products/{id}` | Détail d'un produit | 200, 404 |
| POST | `/api/products` | Création | 201 + `Location` |
| PUT | `/api/products/{id}` | Modification | 200, 404 |
| DELETE | `/api/products/{id}` | Suppression | 204, 404 |

```bash
curl -X POST localhost:8081/api/products -H "Content-Type: application/json" \
  -d '{"name":"Casque","description":"Sans fil","price":79.90,"stock":10}'
```

### order-service (http://localhost:8082)

| Méthode | URL | Description | Réponses |
|---|---|---|---|
| POST | `/api/orders` | Passer une commande | 201 + `Location` |
| GET | `/api/orders/{id}` | Détail d'une commande | 200, 404 |
| GET | `/api/orders` | Toutes les commandes | 200 |
| GET | `/api/orders?email=x` | Commandes d'un client | 200 |

```bash
curl -X POST localhost:8082/api/orders -H "Content-Type: application/json" \
  -d '{"customerEmail":"alice@test.fr","items":[{"productId":1,"quantity":2}]}'
```

> Pour l'instant, une commande est enregistrée en `PENDING`, avec un prix à 0 : order-service n'appelle pas encore product-service. C'est le branchement gRPC de la tâche T2.4.

Les erreurs sont renvoyées en JSON : `{"error": "Produit non trouvé : 4", "status": 404}`.

## Avancement

| Sprint | Contenu | État |
|---|---|---|
| 1 | Découpage en product-service et order-service, CRUD, tests | ✅ |
| 2 | gRPC, Redis, notification-service | en cours |
| 3 | PostgreSQL, Docker, docker-compose, Docker Hub | à faire |
| 4 | Kubernetes (manifests, Ingress) | à faire |
| 5 | Sécurité (RBAC, NetworkPolicies), rapport | à faire |

## Technologies

Java 17 · Spring Boot 3.5 · Spring Data JPA · H2 / PostgreSQL · gRPC (net.devh) · Redis pub/sub · Docker · Kubernetes (minikube, Ingress NGINX)

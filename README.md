# Projet de programmation distribuée – Mini e-commerce

Application e-commerce découpée en **3 microservices Spring Boot**. Ils communiquent en **REST**, en **gRPC** et par **événements Redis**. Ils sont conteneurisés avec **Docker** et déployés dans **Kubernetes** (minikube).

Projet en binôme, Master MLSD, rendu le 27/12/2026.

| Document | Contenu |
|---|---|
| [TASKS.md](TASKS.md) | **Liste des tâches : qui fait quoi, dans quel ordre** |
| [k8s/README.md](k8s/README.md) | **Déploiement dans Kubernetes, pas à pas** |
| [PLAN_SPRINTS.md](PLAN_SPRINTS.md) | Sujet, architecture, calendrier, organisation |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Conventions de commits, de branches et de PR |

## Architecture

```
                        Client
                          │  HTTP
                 ┌────────▼────────┐
                 │ Ingress (NGINX) │  gateway Kubernetes
                 └──┬──────┬─────┬─┘
     /api/products  │      │     │  /api/notifications
          ┌─────────▼──┐ ┌─▼─────┴────┐        ┌──────────────────────┐
          │  product-  │◄│   order-   │──────► │ notification-service │
          │  service   │ │  service   │ Redis  │ (abonné au canal     │
          │ REST + gRPC│ │   REST     │ pub/sub│  "orders")           │
          └─────┬──────┘ └─────┬──────┘        └──────────┬───────────┘
            gRPC :9090 ◄───────┘                          │
                │              │                          │
          ┌─────▼──────────────▼──────────────────────────▼─────┐
          │ PostgreSQL : productdb · orderdb · notificationdb   │
          └─────────────────────────────────────────────────────┘
```

| Service | Port local | Rôle |
|---|---|---|
| `product-service` | 8081 (gRPC 9090) | Catalogue et stock. API REST, et serveur gRPC `GetProduct` / `DecreaseStock` |
| `order-service` | 8082 | Commandes. Vérifie et baisse le stock **via gRPC**, puis publie `ORDER_CREATED` **sur Redis** |
| `notification-service` | 8083 | S'abonne au canal Redis `orders` et enregistre une notification par commande |

Pour une commande, order-service :
1. vérifie tous les produits par gRPC (rien n'est modifié si un stock est insuffisant) ;
2. baisse les stocks ;
3. enregistre la commande en `CONFIRMED` ;
4. publie l'événement. notification-service le reçoit et crée la notification.

## Lancer le projet

Trois façons, de la plus simple à la plus complète.

### 1. Tout avec Docker (le plus rapide)

```bash
cp .env.example .env            # puis choisir un mot de passe (DB_PASSWORD)
docker compose up -d --build    # Redis, PostgreSQL et les 3 services
docker compose ps               # attendre que les 5 conteneurs soient "healthy"
```
Les services répondent sur `localhost:8081`, `8082` et `8083`. Si un port est déjà pris (PostgreSQL local sur 5432, par exemple), changez-le dans `.env`.

### 2. Services en local avec Gradle (pour développer)

Par défaut, chaque service utilise une base **H2 en mémoire**. Seul Redis est nécessaire, pour les événements :
```bash
docker compose up -d redis
cd product-service && ./gradlew bootRun        # Windows : .\gradlew.bat bootRun
cd order-service && ./gradlew bootRun          # dans un 2e terminal
cd notification-service && ./gradlew bootRun   # dans un 3e terminal
```
Tests d'un service : `./gradlew test` dans son dossier. Ils ne demandent ni Redis ni PostgreSQL.

### 3. Kubernetes (minikube)

Les images sont publiées sur Docker Hub : `yahnht/product-service:1.0`, `yahnht/order-service:1.0` et `yahnht/notification-service:1.0`.
Toutes les étapes sont dans **[k8s/README.md](k8s/README.md)**. En résumé :
```bash
kubectl apply -f k8s/namespace.yaml
kubectl create secret generic postgres-secret -n ecommerce --from-literal=DB_USER=mlsd --from-literal=DB_PASSWORD=<mdp>
kubectl apply -k k8s/
minikube tunnel        # dans un terminal à part, puis : curl http://127.0.0.1/api/products
```

## API

Les exemples visent les services lancés en local. Via l'Ingress de Kubernetes, remplacez `localhost:808x` par `127.0.0.1`.

### product-service (:8081)

| Méthode | URL | Description | Réponses |
|---|---|---|---|
| GET | `/api/products` | Liste des produits (3 produits de démo) | 200 |
| GET | `/api/products/{id}` | Détail d'un produit | 200, 404 |
| POST | `/api/products` | Création | 201 + `Location` |
| PUT | `/api/products/{id}` | Modification | 200, 404 |
| DELETE | `/api/products/{id}` | Suppression | 204, 404 |

### order-service (:8082)

| Méthode | URL | Description | Réponses |
|---|---|---|---|
| POST | `/api/orders` | Passer une commande | 201, 400 (requête invalide), 404 (produit inconnu), 409 (stock insuffisant), 503 (product-service indisponible) |
| GET | `/api/orders/{id}` | Détail d'une commande | 200, 404 |
| GET | `/api/orders` · `/api/orders?email=x` | Toutes les commandes, ou celles d'un client | 200 |

```bash
curl -X POST localhost:8082/api/orders -H "Content-Type: application/json" \
  -d '{"customerEmail":"alice@test.fr","items":[{"productId":1,"quantity":2}]}'
# → 201 {"status":"CONFIRMED","totalAmount":179.98,...} et le stock du produit 1 passe de 15 à 13
```

### notification-service (:8083)

| Méthode | URL | Description |
|---|---|---|
| GET | `/api/notifications` · `/api/notifications?email=x` | Notifications reçues (une par commande confirmée) |
| GET | `/api/notifications/{id}` | Détail d'une notification (404 si inconnue) |

### Commun aux 3 services

- Erreurs en JSON : `{"error": "Produit non trouvé : 4", "status": 404}`.
- Santé : `/actuator/health`, `/actuator/health/liveness` et `/actuator/health/readiness`. Ils servent au healthcheck de docker-compose et aux sondes de Kubernetes.

### Contrat gRPC et événements

- **gRPC** : `src/main/proto/product.proto`, avec une copie identique dans product-service (serveur) et dans order-service (client). Une modification doit être faite dans les deux.
- **Redis** : canal `orders`, message JSON :
  `{"type":"ORDER_CREATED","orderId":12,"customerEmail":"a@b.fr","totalAmount":"139.98","createdAt":"..."}`

## Avancement

| Sprint | Contenu | État |
|---|---|---|
| 1 | Découpage en product-service et order-service, CRUD, tests | ✅ |
| 2 | gRPC, Redis, notification-service | ✅ |
| 3 | PostgreSQL, Dockerfiles, docker-compose, Docker Hub | ✅ |
| 4 | Kubernetes : manifests et Ingress écrits, **à tester sur minikube** | en cours |
| 5 | Sécurité (RBAC, NetworkPolicies, images), rapport | à faire |

## Technologies

Java 17 · Spring Boot 3.5 · Spring Data JPA · Actuator · H2 / PostgreSQL 16 · gRPC (net.devh) · Redis 7 pub/sub · Docker / docker-compose · Docker Hub · Kubernetes (minikube, Kustomize, Ingress NGINX)

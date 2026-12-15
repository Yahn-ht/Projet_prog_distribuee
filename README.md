# Mini e-commerce distribué

Projet de programmation distribuée (Master MLSD) : une petite boutique en ligne découpée en **3 microservices Spring Boot**.
- Les services communiquent en **REST**, en **gRPC** et par **événements Redis**.
- Ils sont conteneurisés avec **Docker** et publiés sur **Docker Hub**.
- Ils sont déployés dans **Kubernetes** (minikube), derrière une gateway **Ingress**.

---

## Sommaire

1. [Ce que fait l'application](#1-ce-que-fait-lapplication)
2. [Architecture](#2-architecture)
3. [Technologies](#3-technologies)
4. [Structure du projet](#4-structure-du-projet)
5. [Lancer le projet sur minikube](#5-lancer-le-projet-sur-minikube)
6. [Tester le scénario complet](#6-tester-le-scénario-complet)
7. [En cas de problème](#7-en-cas-de-problème)
8. [Autres façons de lancer le projet](#8-autres-façons-de-lancer-le-projet-docker-compose-gradle)
9. [Référence de l'API](#9-référence-de-lapi)
10. [Configuration](#10-configuration)

---

## 1. Ce que fait l'application

- **Catalogue** : consulter, créer, modifier et supprimer des produits, chacun avec un prix et un stock.
- **Commandes** : un client passe une commande (son email et une liste « produit + quantité »).
  - La commande est refusée si un produit n'existe pas ou si le stock est insuffisant.
  - Sinon, le stock est décrémenté et la commande est enregistrée comme `CONFIRMED`, avec le prix et le total calculés.
- **Notifications** : chaque commande confirmée déclenche une notification (« Commande #12 confirmée (179.98 €) »), consultable par email.

Au démarrage, la base contient 3 produits de démonstration : un clavier, une souris et un écran.

## 2. Architecture

```
                              Client (curl, navigateur…)
                                         │ HTTP
                          ┌──────────────▼───────────────┐
                          │   Ingress NGINX (gateway)    │  point d'entrée unique du cluster
                          └──┬──────────────┬─────────┬──┘
             /api/products   │  /api/orders │         │  /api/notifications
                  ┌──────────▼───┐   ┌──────▼───────┐ │  ┌──────────────────────┐
                  │   product-   │   │    order-    │ └─►│ notification-service │
                  │   service    │◄──│   service    │    │  REST                │
                  │              │   │              │    │                      │
                  │ REST + gRPC  │   │    REST      │    └──────────▲───────────┘
                  └──────┬───────┘   └──┬────────┬──┘               │ s'abonne
                         │              │        │ publie            │
                         │              │        ▼ ORDER_CREATED     │
                         │              │   ┌─────────┐              │
                         │              │   │  Redis  │──────────────┘
                         │              │   └─────────┘  canal "orders"
                  ┌──────▼──────────────▼─────────────────────────────────┐
                  │ PostgreSQL : productdb · orderdb · notificationdb      │
                  └────────────────────────────────────────────────────────┘
```
`◄──` entre order-service et product-service : appel **gRPC** (port 9090, interne au cluster). Les autres flèches HTTP passent par l'Ingress.

| Service | Responsabilité | Expose | Appelle |
|---|---|---|---|
| **product-service** | Catalogue et stock | REST `/api/products` (8080) et serveur **gRPC** `ProductGrpc` (9090) | PostgreSQL `productdb` |
| **order-service** | Commandes | REST `/api/orders` (8080) | product-service en **gRPC**, Redis (publication), PostgreSQL `orderdb` |
| **notification-service** | Notifications | REST `/api/notifications` (8080) | Redis (abonnement), PostgreSQL `notificationdb` |

Chaque service a **sa propre base**, et aucun ne lit la base d'un autre : c'est le principe *database per service*.

### Déroulement d'une commande

```
Client          order-service                  product-service          Redis          notification-service
  │ POST /api/orders │                                │                    │                    │
  │─────────────────►│ 1. GetProduct (gRPC) ×N ──────►│                    │                    │
  │                  │◄──────── nom, prix, stock ─────│                    │                    │
  │                  │   stock insuffisant ? → 409, rien n'est modifié     │                    │
  │                  │ 2. DecreaseStock (gRPC) ×N ───►│ stock -= quantité  │                    │
  │                  │ 3. enregistre la commande (CONFIRMED, total)        │                    │
  │                  │ 4. PUBLISH orders {ORDER_CREATED…} ───────────────►│                    │
  │◄── 201 Created ──│                                │                    │───── message ─────►│
  │                  │                                │                    │  5. enregistre la  │
  │                  │                                │                    │     notification   │
```

- La commande vérifie **tous** les produits avant de toucher au moindre stock.
- Si Redis est indisponible, la commande réussit quand même : l'erreur est seulement journalisée.
- Si product-service est indisponible, order-service répond **503**.

> **Limite connue :** si deux commandes simultanées prennent le même stock, `DecreaseStock` peut échouer sur le 2e produit alors que le 1er a déjà été décrémenté. La solution complète serait une compensation (pattern **Saga**).

## 3. Technologies

| Technologie | Rôle dans le projet |
|---|---|
| **Java 17**, **Spring Boot 3.5** | Les 3 microservices (Spring Web, Spring Data JPA, Validation) |
| **Spring Boot Actuator** | `/actuator/health/liveness` et `/readiness` : sondes Kubernetes et healthchecks Docker |
| **gRPC** + Protocol Buffers (`net.devh` grpc-spring-boot-starter 3.1, gRPC 1.63, protobuf 3.25) | Communication synchrone order-service → product-service (contrat `product.proto`) |
| **Redis 7** (pub/sub) | Communication asynchrone par événements : order-service → notification-service |
| **PostgreSQL 16** | Une base par service (profil Spring `postgres`) |
| **H2** | Base en mémoire, utilisée par défaut en développement et dans les tests |
| **Gradle 9** (wrapper inclus) | Build de chaque service |
| **JUnit 5**, **Mockito**, **MockMvc** | Tests unitaires et tests des controllers (51 tests) |
| **Docker** (images multi-étapes, utilisateur non-root) | Conteneurisation des 3 services |
| **Docker Hub** | Registre des images : `yahnht/product-service:1.0`, `yahnht/order-service:1.0`, `yahnht/notification-service:1.0` |
| **Docker Compose** | Toute l'application en local, avec une seule commande |
| **Kubernetes** (minikube) | Déploiement : Deployments, Services, PersistentVolumeClaim, ConfigMap, Secret |
| **Kustomize** (intégré à kubectl) | Application de tous les manifests en une commande (`kubectl apply -k k8s/`) |
| **Ingress NGINX** | Gateway : un seul point d'entrée HTTP, routé vers les 3 services |
| **Calico** | Plugin réseau de minikube (nécessaire aux NetworkPolicies) |

## 4. Structure du projet

```
.
├── README.md                      ce document
├── docker-compose.yml             toute l'application en local (Redis, PostgreSQL, 3 services)
├── .env.example                   modèle des variables pour docker-compose (copier en .env)
│
├── product-service/               microservice catalogue et stock
├── order-service/                 microservice commandes
├── notification-service/          microservice notifications
│
└── k8s/                           déploiement Kubernetes
    ├── kustomization.yaml         liste de tout ce que `kubectl apply -k k8s/` applique
    ├── namespace.yaml             namespace "ecommerce"
    ├── infra/
    │   ├── postgres/
    │   │   ├── configmap-init.yaml          script de création des 3 bases
    │   │   ├── pvc.yaml                     volume persistant (1 Gi) : les données survivent aux redémarrages
    │   │   ├── deployment.yaml
    │   │   ├── service.yaml                 → postgres:5432
    │   │   └── postgres-secret.example.yaml modèle du Secret (le vrai n'est jamais commité)
    │   └── redis/
    │       ├── deployment.yaml
    │       └── service.yaml                 → redis:6379
    ├── apps/                      un Deployment et un Service par microservice
    │   ├── product-service/       → product-service:8080 (http) et :9090 (grpc)
    │   ├── order-service/         → order-service:8080
    │   └── notification-service/  → notification-service:8080
    └── ingress/
        └── ingress.yaml           /api/products, /api/orders, /api/notifications
```

Les 3 services suivent la même organisation, celle d'un projet Spring Boot classique :

```
<service>/
├── Dockerfile                     image en 2 étapes : build Gradle, puis JRE Alpine (utilisateur non-root)
├── build.gradle                   dépendances (et génération du code gRPC pour product et order)
├── gradlew, gradlew.bat, gradle/  wrapper Gradle : rien à installer
└── src/
    ├── main/
    │   ├── proto/product.proto    contrat gRPC (product-service et order-service uniquement)
    │   ├── java/com/mlsd/<service>/
    │   │   ├── web/               controllers REST
    │   │   ├── service/           logique métier
    │   │   ├── entity/            entités JPA
    │   │   ├── repository/        accès à la base (Spring Data)
    │   │   ├── exception/         exceptions métier et ApiExceptionHandler (erreurs en JSON)
    │   │   ├── grpc/              (product)       serveur gRPC
    │   │   ├── client/            (order)         client gRPC vers product-service
    │   │   ├── event/             (order, notif.) publication / réception des événements Redis
    │   │   ├── dto/               (order)         corps des requêtes
    │   │   └── config/            initialisation des données, configuration Redis
    │   └── resources/
    │       ├── application.properties           configuration par défaut (H2, ports locaux)
    │       └── application-postgres.properties  profil "postgres" (Docker et Kubernetes)
    └── test/                      tests JUnit / Mockito / MockMvc
```

> Le contrat gRPC `product.proto` existe en **deux copies identiques** : dans product-service (le serveur) et dans order-service (le client). Une modification doit être faite dans les deux.

## 5. Lancer le projet sur minikube

Les images sont déjà publiées sur Docker Hub : **il n'y a rien à compiler.** Toutes les commandes se lancent depuis la racine du projet.

### 5.1 Prérequis

- **Docker Desktop**, avec au moins 8 Go de mémoire allouée (Settings → Resources).
- **kubectl** et **minikube**.

### 5.2 Démarrer le cluster

```bash
minikube start --driver=docker --cni=calico --memory=6144 --cpus=4
minikube addons enable ingress

kubectl get nodes                       # STATUS doit être Ready
kubectl get pods -n ingress-nginx       # le pod ingress-nginx-controller doit être Running
```

> **Sous Windows (Docker Desktop / WSL2)**, le pod `calico-node` peut rester en `CreateContainerError` (« mkdir /sys/kernel/security: read-only file system »). Voir la [section 7](#7-en-cas-de-problème).

### 5.3 Déployer l'application

```bash
# 1. Le namespace
kubectl apply -f k8s/namespace.yaml

# 2. Le Secret PostgreSQL (choisir un mot de passe ; il n'est jamais écrit dans le projet)
kubectl create secret generic postgres-secret -n ecommerce \
  --from-literal=DB_USER=mlsd \
  --from-literal=DB_PASSWORD=<un-mot-de-passe>

# 3. Tout le reste : PostgreSQL, Redis, les 3 services et l'Ingress
kubectl apply -k k8s/

# 4. Attendre que les 5 pods soient prêts (1 à 3 min) ; Ctrl+C pour quitter
kubectl get pods -n ecommerce -w
```

Résultat attendu :
```
NAME                                    READY   STATUS
notification-service-xxxxx              1/1     Running
order-service-xxxxx                     1/1     Running
postgres-xxxxx                          1/1     Running
product-service-xxxxx                   1/1     Running
redis-xxxxx                             1/1     Running
```

### 5.4 Ouvrir l'accès à l'Ingress

Dans un **terminal à part, à laisser ouvert** (il peut demander le mot de passe administrateur) :
```bash
minikube tunnel
```
L'application répond alors sur **http://127.0.0.1**.

### 5.5 Ce que contiennent les manifests

- **Microservices** (`k8s/apps/`) :
  - 1 réplique chacun, image `yahnht/<service>:1.0` ;
  - profil Spring `postgres`, identifiants de la base lus dans le Secret ;
  - sondes `startup`, `readiness` et `liveness` sur `/actuator/health/*` : un pod ne reçoit du trafic qu'une fois Spring démarré ;
  - mémoire : 256 Mi demandés, 512 Mi au maximum ;
  - `enableServiceLinks: false`, pour éviter que Kubernetes injecte des variables comme `REDIS_PORT=tcp://…` qui écraseraient la configuration.
- **PostgreSQL** (`k8s/infra/postgres/`) :
  - un volume persistant de 1 Gi ;
  - les 3 bases créées au premier démarrage, grâce à la ConfigMap ;
  - une stratégie `Recreate`, parce que le volume ne peut être monté que par un seul pod à la fois.
- **Redis** (`k8s/infra/redis/`) : il sert seulement au pub/sub, donc sans persistance.
- **Ingress** (`k8s/ingress/`) : routage par préfixe d'URL vers le port `http` de chaque Service. Le port gRPC 9090 de product-service reste **interne** au cluster.

### 5.6 Tout supprimer

```bash
kubectl delete namespace ecommerce       # supprime tout, données comprises
minikube stop                            # arrête le cluster
```

## 6. Tester le scénario complet

Avec `minikube tunnel` lancé :

```bash
# 1. Les 3 produits de démo (le clavier, produit 1, a un stock de 15)
curl http://127.0.0.1/api/products

# 2. Une commande de 2 claviers
curl -X POST http://127.0.0.1/api/orders -H "Content-Type: application/json" \
  -d '{"customerEmail":"alice@test.fr","items":[{"productId":1,"quantity":2}]}'
# → 201 {"status":"CONFIRMED","totalAmount":179.98, ...}

# 3. Le stock du clavier est passé de 15 à 13 (appel gRPC order → product)
curl http://127.0.0.1/api/products/1

# 4. La notification a été créée (événement Redis order → notification)
curl http://127.0.0.1/api/notifications
# → [{"orderId":1,"email":"alice@test.fr","message":"Commande #1 confirmée (179.98 €)", ...}]

# 5. Les erreurs
curl -X POST http://127.0.0.1/api/orders -H "Content-Type: application/json" \
  -d '{"customerEmail":"alice@test.fr","items":[{"productId":3,"quantity":999}]}'   # → 409 stock insuffisant
curl -X POST http://127.0.0.1/api/orders -H "Content-Type: application/json" \
  -d '{"customerEmail":"alice@test.fr","items":[{"productId":42,"quantity":1}]}'    # → 404 produit inconnu

# 6. Les données survivent à un redémarrage complet
kubectl rollout restart deployment -n ecommerce
kubectl get pods -n ecommerce -w         # attendre le retour à 1/1 Running
curl http://127.0.0.1/api/orders         # la commande est toujours là
```

> **PowerShell** : utilisez `curl.exe` au lieu de `curl`, et mettez le JSON dans un fichier (`-d "@commande.json"`) pour éviter les problèmes de guillemets.

Pour observer ce qui se passe à l'intérieur du cluster :
```bash
kubectl logs -f deploy/order-service -n ecommerce                           # logs en direct
kubectl exec -it deploy/redis -n ecommerce -- redis-cli SUBSCRIBE orders    # voir passer les événements
kubectl exec -it deploy/postgres -n ecommerce -- psql -U mlsd -l            # les 3 bases
```

## 7. En cas de problème

| Symptôme (`kubectl get pods -n ecommerce`) | Cause probable | Solution |
|---|---|---|
| `CreateContainerConfigError` | Le Secret `postgres-secret` n'existe pas | Le créer (étape 5.3 n° 2), puis `kubectl rollout restart deployment -n ecommerce` |
| `ContainerCreating` pendant plus de 5 min (`kubectl describe pod` affiche « Pulling image ») | Téléchargement très lent depuis Docker Hub | Télécharger l'image sur le PC, puis la charger dans minikube : `docker pull postgres:16-alpine` et `minikube image load postgres:16-alpine` (même chose pour `redis:7-alpine` et `yahnht/<service>:1.0`) |
| `ImagePullBackOff` | Pas d'accès à Docker Hub (réseau, antivirus) | Même solution, avec `minikube image load` |
| Les 3 services en `CrashLoopBackOff` alors que postgres vient de passer `Running` | Ils ont démarré avant la base | `kubectl rollout restart deployment -n ecommerce` |
| `0/1 Running` pendant plus de 3 min | Spring ne démarre pas, ou n'arrive pas à joindre PostgreSQL ou Redis | `kubectl logs deploy/<service> -n ecommerce` |
| `CrashLoopBackOff` sur postgres | Le volume a été créé avec un autre mot de passe | `kubectl delete namespace ecommerce`, puis on recommence l'étape 5.3 |
| `curl 127.0.0.1` ne répond pas | `minikube tunnel` n'est pas lancé | Le lancer dans un terminal à part |
| `calico-node` en `CreateContainerError` (Windows / WSL2) | Calico veut monter `/sys/kernel/security`, en lecture seule sous WSL2 | Retirer ce volume (à refaire après chaque `minikube delete`) : `kubectl patch ds calico-node -n kube-system --type=json -p '[{"op":"remove","path":"/spec/template/spec/containers/0/volumeMounts/7"},{"op":"remove","path":"/spec/template/spec/volumes/6"}]'`. Vérifiez d'abord avec `kubectl get ds calico-node -n kube-system -o yaml` que ces index correspondent bien au volume `sys-kernel-security` |
| « certificate signed by unknown authority » (kubectl, Gradle) | Un antivirus (Avast…) intercepte le HTTPS | Ajouter une exception pour 127.0.0.1, ou désactiver l'analyse HTTPS |

## 8. Autres façons de lancer le projet (Docker Compose, Gradle)

### Docker Compose : toute l'application sans Kubernetes

```bash
cp .env.example .env              # puis choisir DB_PASSWORD ; changer les ports s'ils sont déjà pris
docker compose up -d --build      # Redis, PostgreSQL et les 3 services (construits depuis les sources)
docker compose ps                 # attendre que les 5 conteneurs soient "healthy"
```
Les services répondent sur `localhost:8081` (produits), `localhost:8082` (commandes) et `localhost:8083` (notifications). Les données sont conservées dans un volume Docker. `docker compose down -v` arrête tout et les supprime.

### Gradle : un service à la fois, pour développer

Par défaut, chaque service utilise une base **H2 en mémoire** : il n'y a pas de PostgreSQL à installer. Seul Redis est nécessaire, pour les événements :
```bash
docker compose up -d redis
cd product-service && ./gradlew bootRun          # Windows : .\gradlew.bat bootRun
cd order-service && ./gradlew bootRun            # 2e terminal
cd notification-service && ./gradlew bootRun     # 3e terminal
```
Tests : `./gradlew test` dans le dossier d'un service. Ils ne demandent ni Redis ni PostgreSQL.

### Publier une nouvelle version des images

```bash
# dans .env : DOCKERHUB_USER=<compte> et TAG=1.1
docker compose build
docker compose push product-service order-service notification-service
```
Il faut ensuite mettre à jour le tag de l'image dans `k8s/apps/*/deployment.yaml`, puis lancer `kubectl apply -k k8s/`.

## 9. Référence de l'API

Via l'Ingress, toutes les routes sont sur `http://127.0.0.1`. Avec docker-compose ou Gradle, chaque service a son port : 8081, 8082 ou 8083.

### product-service

| Méthode | URL | Description | Réponses |
|---|---|---|---|
| GET | `/api/products` | Liste des produits | 200 |
| GET | `/api/products/{id}` | Détail d'un produit | 200, 404 |
| POST | `/api/products` | Création (`{"name","description","price","stock"}`) | 201 + `Location` |
| PUT | `/api/products/{id}` | Modification | 200, 404 |
| DELETE | `/api/products/{id}` | Suppression | 204, 404 |

Le service gRPC `ProductGrpc` écoute sur le port 9090 :
- `GetProduct(id)` renvoie le nom, le prix et le stock, ou `NOT_FOUND` si le produit n'existe pas ;
- `DecreaseStock(id, quantity)` renvoie `ok=false`, sans rien modifier, si le stock est insuffisant.

### order-service

| Méthode | URL | Description | Réponses |
|---|---|---|---|
| POST | `/api/orders` | Passer une commande (`{"customerEmail","items":[{"productId","quantity"}]}`) | 201, 400 (requête invalide), 404 (produit inconnu), 409 (stock insuffisant), 503 (product-service indisponible) |
| GET | `/api/orders/{id}` | Détail d'une commande | 200, 404 |
| GET | `/api/orders` · `/api/orders?email=x` | Toutes les commandes, ou celles d'un client | 200 |

Événement publié sur le canal Redis `orders` après chaque commande confirmée :
```json
{"type":"ORDER_CREATED","orderId":12,"customerEmail":"a@b.fr","totalAmount":"139.98","createdAt":"2026-12-20T10:00:00"}
```

### notification-service

| Méthode | URL | Description | Réponses |
|---|---|---|---|
| GET | `/api/notifications` · `/api/notifications?email=x` | Toutes les notifications, ou celles d'un client | 200 |
| GET | `/api/notifications/{id}` | Détail d'une notification | 200, 404 |

### Commun aux 3 services

- Les erreurs sont renvoyées en JSON : `{"error": "Produit non trouvé : 4", "status": 404}`.
- Santé : `/actuator/health`, `/actuator/health/liveness` et `/actuator/health/readiness`.

## 10. Configuration

Les services se configurent par variables d'environnement. Docker Compose et les manifests Kubernetes les renseignent.

| Variable | Défaut (développement) | Rôle |
|---|---|---|
| `SERVER_PORT` | 8081 / 8082 / 8083 | Port HTTP. **8080** dans les conteneurs |
| `SPRING_PROFILES_ACTIVE` | *(vide → H2)* | `postgres` pour utiliser PostgreSQL |
| `DB_HOST`, `DB_PORT` | `localhost`, `5432` | Adresse de PostgreSQL (profil `postgres`) |
| `DB_USER`, `DB_PASSWORD` | — | Identifiants PostgreSQL (le Secret `postgres-secret` dans Kubernetes) |
| `REDIS_HOST`, `REDIS_PORT` | `localhost`, `6379` | Adresse de Redis (order-service et notification-service) |
| `PRODUCT_GRPC_ADDRESS` | `static://localhost:9090` | Adresse gRPC de product-service (order-service) |

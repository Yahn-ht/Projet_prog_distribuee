# TASKS – Liste des tâches

Backlog détaillé du projet, pour la binôme **et** pour l'agent de code.
Vue d'ensemble et calendrier : [PLAN_SPRINTS.md](PLAN_SPRINTS.md). Conventions Git : [CONTRIBUTING.md](CONTRIBUTING.md).

## Qui fait quoi ?

On travaille sur **deux pistes parallèles** qui ne touchent pas aux mêmes fichiers, donc pas de conflits.

| Piste       | Qui     | Thème                                                                 | Prochaine tâche |
| ----------- | ------- | ---------------------------------------------------------------------- | ---------------- |
| **A** | Yahn    | gRPC entre order-service et product-service, puis Docker et Kubernetes | **T5.2** |
| **B** | binôme | Redis, notification-service, PostgreSQL, **tests sur le cluster**, RBAC | **T4.1 puis T5.1** |

### 📍 Où en est-on ? (mis à jour le 15/12)

- **Sprints 1, 2 et 3 terminés** : les 3 services, le gRPC, les événements Redis, PostgreSQL, docker-compose (T3.3) et les images publiées sur Docker Hub (T3.4 : `yahnht/<service>:1.0`).
- **Sprint 4 terminé et testé sur le minikube de Yahn (15/12)** : les manifests de [`k8s/`](k8s/README.md) se déploient (5 pods `1/1 Running`), et le scénario complet passe via l'Ingress : commande 201 → stock 15 → 13 → notification « Commande #1 confirmée (179.98 €) », 409 si stock insuffisant, 404 si produit inconnu. Après `kubectl rollout restart` de tout le namespace (PostgreSQL compris), les commandes, le stock et les notifications sont toujours là, et une nouvelle commande crée bien sa notification.
- Seul reste du Sprint 4 : **minikube sur le PC de la binôme** (T4.1), pour pouvoir faire le Sprint 5 et la démo chacun de son côté.
- Changement du 15/12 : le contrat gRPC est maintenant dans `src/main/proto/` de product-service **et** de order-service (plus de dossier `proto/` à la racine), et chaque image se construit depuis le dossier de son service.

👉 **B, à faire maintenant, dans cet ordre :**

1. `git checkout main && git pull`.
2. **T4.1 – minikube sur ton PC**, si ce n'est pas encore fait. ⚠️ Lire d'abord les **Notes de blocage** en bas de page (correctif Calico, Avast, images lentes).
3. **Déployer l'appli chez toi** en suivant [k8s/README.md](k8s/README.md) (sections 2 et 3) : ça a marché tel quel chez Yahn. Refaire le scénario permet d'avoir tes propres 📸 pour le rapport (pods Running, chaque `curl`), dans `docs/screenshots/`.
4. **T5.1 (RBAC)**, puis **T5.3 (sécurité des images)**.

👉 **A (Yahn)** : **T5.2 (NetworkPolicies)**, puis **T5.4 (README final)**. Les 📸 du scénario T4.5 restent à faire (captures d'écran manuelles).

## Comment travailler sur une tâche

1. `git checkout main && git pull` pour partir de la dernière version.
2. Dans ce fichier, passer la tâche de `[ ]` à `[~]`.
3. Créer la branche : `git checkout -b <type>/T<id>-<description>`, par exemple `feat/T2.7-notification-service`.
4. Coder, et vérifier **tous** les points « Fini quand ».
5. Passer la tâche à `[x]`, commiter (voir [CONTRIBUTING.md](CONTRIBUTING.md)), pousser, ouvrir une PR vers `main`. L'autre relit et merge.

Une tâche ne se commence que si ses **dépendances** sont `[x]` sur `main`.
Légende : `[ ]` à faire · `[~]` en cours · `[x]` fait · `[!]` bloqué (expliquer en bas de page)

---

## Décisions techniques (à respecter partout)

| Sujet           | Décision                                                                                                                                                                                                                                                                                                                                         |
| --------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Langage / build | Java 17, Gradle **9.8.2** (wrapper inclus), Spring Boot **3.5.16**                                                                                                                                                                                                                                                                    |
| Services        | `product-service` (8081), `order-service` (8082), `notification-service` (8083) en local ; **8080** dans les conteneurs (`SERVER_PORT=8080`)                                                                                                                                                                                        |
| Packages        | `com.mlsd.productservice`, `com.mlsd.orderservice`, `com.mlsd.notificationservice`                                                                                                                                                                                                                                                          |
| gRPC            | `net.devh:grpc-server-spring-boot-starter` / `grpc-client-spring-boot-starter` **3.1.0.RELEASE** ; `io.grpc` **1.63.0** (`protoc-gen-grpc-java` aussi) ; `protobuf-java` et `protoc` **3.25.1** ; plugin Gradle `com.google.protobuf` **0.9.6**. Serveur gRPC de product-service sur le port **9090** |
| Contrat gRPC    | `src/main/proto/product.proto` dans **product-service** (serveur) **et** order-service (client) : deux copies identiques, à modifier ensemble (déplacé le 15/12)                                                                                                                                                                                                                                                                                 |
| Événements    | Redis pub/sub, canal **`orders`**, messages JSON (format dans T2.8)                                                                                                                                                                                                                                                                       |
| BDD             | **H2** en mémoire par défaut (rien à installer). **PostgreSQL** avec le profil Spring `postgres` (docker-compose et Kubernetes) ; 3 bases : `productdb`, `orderdb`, `notificationdb`                                                                                                                                       |
| Erreurs HTTP    | JSON `{ "error": "...", "status": 404 }` via un `@RestControllerAdvice` dans chaque service                                                                                                                                                                                                                                                   |
| Tests           | JUnit 5 et Mockito ; controllers testés en **MockMvc standalone** (voir `ProductControllerTest`)                                                                                                                                                                                                                                         |
| Docker          | Build lancé **depuis le dossier du service** : `docker build -t <service>:dev <service>` (un `.dockerignore` par service) ; images `<DOCKERHUB_USER>/<service>:<version>`, sans `latest`                                                                                                                                                    |
| Kubernetes      | minikube (`--cni=calico`), namespace **`ecommerce`**, manifests dans `k8s/` (`infra/`, `apps/`, `ingress/`) appliqués avec **Kustomize** (`kubectl apply -k k8s/`), gateway = **Ingress NGINX**. Secret `postgres-secret` créé à la main, jamais commité. **Pas de service mesh**                                                                                                                                                                                         |

---

## Sprint 1 : Découpage en services ✅ (fait le 13/12)

- [X] **T0.2 – Passage en Spring Boot 3.5.16 et choix des versions gRPC** · A
- [X] **T1.1 – `command-service` renommé en `product-service`** (partie commandes retirée) · A
- [X] **T1.2 – CRUD produits complet, erreurs 404 en JSON, 8 tests** · A
- [X] **T1.7 – Squelette `order-service`** (commandes en `PENDING`, sans appel à product-service, 8 tests) · A

---

## Sprint 2 : Communication entre services, du 14 au 18/12

### Piste A : gRPC

- [x] **T2.1 – Contrat `proto/product.proto`** · A

  - Dépend de : —
  - Créer `proto/product.proto` :
    ```proto
    syntax = "proto3";
    option java_multiple_files = true;
    option java_package = "com.mlsd.grpc.product";
    package product;

    service ProductGrpc {
      rpc GetProduct (ProductIdRequest) returns (ProductReply);
      rpc DecreaseStock (DecreaseStockRequest) returns (DecreaseStockReply);
    }
    message ProductIdRequest { int64 id = 1; }
    message ProductReply { int64 id = 1; string name = 2; string price = 3; int32 stock = 4; }
    message DecreaseStockRequest { int64 id = 1; int32 quantity = 2; }
    message DecreaseStockReply { bool ok = 1; string message = 2; int32 remaining_stock = 3; }
    ```
  - Le prix est une `string` pour garder la précision de `BigDecimal`.
  - Fini quand : le fichier est sur `main`.
- [x] **T2.2 – Serveur gRPC dans product-service** · A

  - Dépend de : T2.1
  - `build.gradle` : plugin protobuf, dépendance `grpc-server-spring-boot-starter`, et `sourceSets.main.proto.srcDir '../proto'` (versions : voir les décisions techniques).
  - `grpc/ProductGrpcService.java` (`@GrpcService`) :
    - `GetProduct` renvoie le statut gRPC `NOT_FOUND` si l'id est inconnu ;
    - `DecreaseStock` est `@Transactional` et renvoie `ok=false` sans rien modifier si le stock est insuffisant.
  - `grpc.server.port=9090` dans `application.properties`.
  - Fini quand : tests unitaires du service gRPC OK (stock suffisant, insuffisant, produit inconnu), et le log « gRPC Server started … port: 9090 » apparaît au démarrage.
- [x] **T2.3 – Client gRPC dans order-service** · A

  - Dépend de : T2.1
  - `build.gradle` : plugin protobuf, dépendance `grpc-client-spring-boot-starter`, et `proto` en `srcDir`.
  - `application.properties` :
    ```
    grpc.client.product.address=${PRODUCT_GRPC_ADDRESS:static://localhost:9090}
    grpc.client.product.negotiationType=plaintext
    ```
  - `client/ProductClient.java` avec `@GrpcClient("product")`, deux méthodes `getProduct(id)` et `decreaseStock(id, qty)`, et un **deadline de 3 s** sur chaque appel.
  - Fini quand : test unitaire avec un stub mocké OK.
- [x] **T2.4 – `placeOrder` via gRPC** · A

  - Dépend de : T2.2, T2.3
  - Dans `OrderService.placeOrder` (voir le `TODO T2.4`) :
    1. `GetProduct` pour chaque article. Si un stock est insuffisant, on rejette la commande **avant** de modifier quoi que ce soit.
    2. `DecreaseStock` pour chaque article.
    3. Enregistrer la commande en `CONFIRMED`, avec `productName` et `unitPrice` copiés depuis product-service, et un total correct.
  - Fini quand : avec les 2 services lancés en local, une commande fait baisser le stock visible sur `GET localhost:8081/api/products/{id}`, et le total est juste.
- [x] **T2.5 – Erreurs de order-service** · A

  - Dépend de : T2.4
  - Ajouter `spring-boot-starter-validation`, et `@Valid` sur `OrderRequest` (email valide, au moins 1 article, quantité > 0).
  - Dans `ApiExceptionHandler` :
    - produit inconnu → **404** ;
    - stock insuffisant → **409** ;
    - gRPC `UNAVAILABLE` ou `DEADLINE_EXCEEDED` → **503** ;
    - validation → **400**.
  - Fini quand : tests du controller pour 201, 400, 404, 409 et 503.

### Piste B : événements Redis

- [x] **T2.6 – Redis en local avec docker-compose** · B

  - Dépend de : — (il faut juste Docker Desktop)
  - Créer `docker-compose.yml` à la racine, avec un seul service pour l'instant :
    ```yaml
    services:
      redis:
        image: redis:7-alpine
        ports: ["6379:6379"]
    ```
  - Tester avec deux terminaux :
    - `docker compose exec redis redis-cli SUBSCRIBE orders`
    - `docker compose exec redis redis-cli PUBLISH orders "test"`
  - Fini quand : le message `test` est reçu par le `SUBSCRIBE`. 📸 Capture dans `docs/screenshots/`.
- [x] **T2.7 – notification-service** · B

  - Dépend de : T2.6
  - Nouveau projet `notification-service/` : copier la structure de `order-service` (wrapper Gradle, `build.gradle`, `.gitignore`, Dockerfile) et changer les noms. Package `com.mlsd.notificationservice`, port local **8083** (`server.port=${SERVER_PORT:8083}`), base H2 `notificationdb`.
  - Dépendance `spring-boot-starter-data-redis`, avec `spring.data.redis.host=${REDIS_HOST:localhost}`.
  - Entité `Notification` (`id`, `orderId`, `email`, `message`, `receivedAt`) et son repository.
  - `OrderEventListener` : un `RedisMessageListenerContainer` abonné au canal `orders`. Il lit le JSON (format dans T2.8) et enregistre une notification du type « Commande #12 confirmée (139.98 €) ». Un message illisible est **loggé, sans planter le service**.
  - Endpoints `GET /api/notifications` et `GET /api/notifications?email=`.
  - Fini quand :
    - tests du listener (JSON valide et JSON invalide) et du controller OK ;
    - avec Redis lancé, `docker compose exec redis redis-cli PUBLISH orders '{"type":"ORDER_CREATED","orderId":1,"customerEmail":"a@b.fr","totalAmount":"10.00","createdAt":"2026-12-15T10:00:00"}'` crée une notification visible sur `GET localhost:8083/api/notifications`. 📸
- [x] **T2.8 – order-service publie `ORDER_CREATED`** · A ou B (le premier libre)

  - Dépend de : T2.4, T2.6
  - Dépendance `spring-boot-starter-data-redis` dans order-service, avec `spring.data.redis.host=${REDIS_HOST:localhost}`.
  - Après l'enregistrement d'une commande `CONFIRMED`, publier sur le canal `orders` :
    ```json
    {"type":"ORDER_CREATED","orderId":12,"customerEmail":"a@b.fr","totalAmount":"139.98","createdAt":"2026-12-20T10:00:00"}
    ```
  - Si Redis est indisponible, on **logge l'erreur sans faire échouer la commande**.
  - Fini quand : scénario complet en local (Redis et les 3 services lancés) : `POST /api/orders` fait apparaître la notification sur `GET localhost:8083/api/notifications`. 📸

---

## Sprint 3 : Base de données et Docker, du 19 au 21/12

- [x] **T3.1 – PostgreSQL (profil `postgres`)** · B

  - Dépend de : T2.7
  - Dans `docker-compose.yml`, ajouter `postgres:16-alpine` (port 5432). Le mot de passe vient d'un fichier `.env`, qui n'est pas commité ; seul un `.env.example` l'est. Ajouter aussi un script `docker/postgres/init.sql` qui crée `productdb`, `orderdb` et `notificationdb`.
  - Dans les 3 services :
    - dépendance `runtimeOnly 'org.postgresql:postgresql'` ;
    - un fichier `application-postgres.properties` contenant `spring.datasource.url=jdbc:postgresql://${DB_HOST:localhost}:5432/<db>`, `username=${DB_USER}` et `password=${DB_PASSWORD}`.
  - `DataInitializer` de product-service : n'insérer les produits de démo **que si la table est vide**.
  - Fini quand : chaque service démarré avec `SPRING_PROFILES_ACTIVE=postgres` écrit dans sa base, et les données restent après un redémarrage du service.
- [x] **T3.2 – Dockerfiles construits depuis la racine** · A
  - ⚠️ Remplacé le 15/12 : le contrat gRPC a été déplacé dans les services, et chaque Dockerfile se construit de nouveau depuis le dossier de son service.

  - Dépend de : T2.2, T2.7
  - Adapter les 3 Dockerfiles pour un build lancé depuis la racine : `COPY product-service/... ` et `COPY proto proto`. Garder `ENV SERVER_PORT=8080` et l'utilisateur non-root.
  - Ajouter un `.dockerignore` à la racine : `**/build`, `**/.gradle`, `.git`, `docs`.
  - Fini quand : `docker build -f <service>/Dockerfile -t <service>:dev .` passe pour les 3 services.
- [x] **T3.3 – docker-compose complet** · A (fait par Yahn le 15/12)

  - Dépend de : T3.1, T3.2, T2.8
  - Ajouter les 3 services à `docker-compose.yml` (`build: ./<service>`, image `${DOCKERHUB_USER}/<service>:${TAG}`).
  - Variables d'environnement : `SPRING_PROFILES_ACTIVE=postgres`, `DB_HOST=postgres`, `REDIS_HOST=redis`, `PRODUCT_GRPC_ADDRESS=static://product-service:9090`.
  - Ports exposés : 8081, 8082 et 8083.
  - Fini quand : `docker compose up --build` lance tout, et le scénario commande → stock → notification fonctionne. 📸
  - Fait : healthchecks sur `/actuator/health/readiness` (Spring Boot Actuator ajouté aux 3 services), `depends_on` sur la santé de postgres, redis et product-service. Vérifié : commande 201 (stock 15 → 13), notification créée, 409, 404, et données conservées après redémarrage.
- [x] **T3.4 – Images sur Docker Hub** · A

  - Dépend de : T3.2
  - Créer ou partager le compte Docker Hub, puis `docker login` avec un **access token**.
  - Construire et pousser `<user>/product-service:1.0`, `<user>/order-service:1.0` et `<user>/notification-service:1.0`.
  - Fini quand : les 3 images sont visibles sur Docker Hub. 📸
  - Fait le 15/12 : `yahnht/product-service:1.0`, `yahnht/order-service:1.0` et `yahnht/notification-service:1.0`, publiques (https://hub.docker.com/u/yahnht).
  - Pour publier une nouvelle version : mettre `TAG=1.1` dans `.env`, puis `docker compose build` et `docker compose push product-service order-service notification-service`. Mettre ensuite à jour le tag dans `k8s/apps/*/deployment.yaml`.

---

## Sprint 4 : Kubernetes, du 22 au 24/12

- [~] **T4.1 – Installer minikube** · A **et** B (chacun sur son PC, **à lancer dès que possible**, car l'installation est longue)

  - Installer kubectl et minikube, et allouer au moins 8 Go à Docker Desktop.
  - `minikube start --driver=docker --cni=calico --memory=6144 --cpus=4`, puis `minikube addons enable ingress`.
  - Fini quand : `kubectl get nodes` affiche `Ready`, et le pod ingress-nginx est `Running`.
- [x] **T4.2 – Manifests des 3 services** · A (validé sur minikube le 15/12)

  - Dépend de : T3.4, T4.1
  - `k8s/00-namespace.yaml` : namespace `ecommerce`.
  - Un fichier `k8s/<service>.yaml` par service, contenant un Deployment et un Service ClusterIP :
    - 1 réplique ;
    - `readinessProbe` et `livenessProbe` HTTP ;
    - requests/limits mémoire 256Mi/512Mi ;
    - les mêmes variables d'environnement que dans docker-compose.
  - Pour product-service, nommer les deux ports du Service : `http` (8080) et `grpc` (9090).
  - Fini quand : les 3 pods sont `Running` (`kubectl get pods -n ecommerce`).
  - Fait : `k8s/apps/<service>/deployment.yaml` et `service.yaml`. Images `yahnht/<service>:1.0`, sondes startup/readiness/liveness sur `/actuator/health/*`, `enableServiceLinks: false` (sinon Kubernetes écrase `REDIS_PORT`), identifiants de la base lus dans le Secret.
- [x] **T4.3 – Redis et PostgreSQL dans Kubernetes** · A (validé sur minikube le 15/12 : `psql -l` liste `productdb`, `orderdb` et `notificationdb`)

  - Dépend de : T3.1, T4.1
  - `k8s/redis.yaml` : Deployment et Service `redis:6379`.
  - `k8s/postgres.yaml` :
    - PVC de 1Gi ;
    - Deployment et Service `postgres:5432` ;
    - ConfigMap contenant `init.sql` (même contenu que `docker/postgres/init.sql`).
  - Le mot de passe va dans un **Secret** : committer `k8s/postgres-secret.example.yaml`, mais pas le vrai fichier (déjà prévu dans le `.gitignore`).
  - Fini quand : `kubectl exec` dans le pod postgres, puis `psql -l`, liste les 3 bases.
  - Fait : `k8s/infra/postgres/` (ConfigMap init, PVC, Deployment, Service, modèle de Secret) et `k8s/infra/redis/`. Le vrai Secret se crée avec `kubectl create secret` (voir k8s/README.md).
- [x] **T4.4 – Ingress (gateway)** · A (validé le 15/12 : `curl http://127.0.0.1/api/products` répond via `minikube tunnel`)

  - Dépend de : T4.2
  - `k8s/ingress.yaml` (`ingressClassName: nginx`) avec trois routes : `/api/products`, `/api/orders` et `/api/notifications`, chacune vers le bon service sur le port 8080.
  - Fini quand : avec `minikube tunnel` lancé, `curl http://127.0.0.1/api/products` répond. 📸
- [x] **T4.5 – Scénario complet dans le cluster** · A (fait sur le minikube de Yahn le 15/12 ; 📸 à refaire à la main pour le rapport)

  - Dépend de : T4.3, T4.4
  - Suivre [k8s/README.md](k8s/README.md), sections 2 et 3. Via l'Ingress : créer une commande, vérifier que le stock a baissé, puis voir la notification. Faire ensuite `kubectl rollout restart` et vérifier que les données sont toujours là.
  - Fini quand : tout fonctionne. 📸 (une capture par étape, pour le rapport)

---

## Sprint 5 : Sécurité et rendu, du 25 au 27/12

- [ ] **T5.1 – RBAC** · B

  - Dépend de : T4.5
  - `k8s/rbac.yaml` :
    - un ServiceAccount par service, avec `automountServiceAccountToken: false` ;
    - un Role `ecommerce-readonly` (get, list et watch sur pods, services et deployments) ;
    - un RoleBinding vers un ServiceAccount `dev-readonly`.
  - Fini quand : `kubectl auth can-i delete pods -n ecommerce --as=system:serviceaccount:ecommerce:dev-readonly` répond `no`. 📸
- [ ] **T5.2 – NetworkPolicies** · A

  - Dépend de : T4.5
  - `k8s/network-policies.yaml` : tout est interdit par défaut (`default-deny`), puis on autorise uniquement :
    - ingress-nginx → les 3 services sur le port 8080 ;
    - order → product sur le port 9090 ;
    - les 3 services → postgres:5432 ;
    - order et notification → redis:6379.
  - Fini quand : le scénario T4.5 fonctionne toujours, **et** un pod de test (`kubectl run tmp --rm -it --image=busybox -n ecommerce`) n'arrive pas à joindre `postgres:5432`. 📸
- [ ] **T5.3 – Sécurité des images** · B

  - Dépend de : T3.4
  - Activer l'authentification à 2 facteurs sur Docker Hub.
  - Scanner les images avec `docker scout cves <image>` et corriger les vulnérabilités critiques si c'est simple.
  - Ajouter `securityContext` (`runAsNonRoot: true`, `allowPrivilegeEscalation: false`) dans les Deployments.
    ⚠️ `runAsNonRoot` exige un utilisateur **numérique**. Or les Dockerfiles font `USER spring:spring`, et le pod serait refusé (« image has non-numeric user »). Il faut donc ajouter aussi `runAsUser` / `runAsGroup` avec l'UID et le GID de `spring` (`docker run --rm --entrypoint id yahnht/product-service:1.0`), ou passer à un `USER` numérique dans les Dockerfiles.
  - Fini quand : captures de la 2FA et des scans. 📸
- [ ] **T5.4 – README final** · A

  - Compléter le [README.md](README.md) : déploiement Kubernetes pas à pas, et un fichier `requests.http` avec le scénario de démo.
- [ ] **T5.5 – Rapport et envoi** · A **et** B

  - Mini-rapport en PDF : ce qui a été fait pour chaque palier, les captures de `docs/screenshots/`, les captures Google labs **de chacun**, et le lien du repo.
  - **Envoi par mail avant le 27/12/2026.**
- [ ] **T5.6 – Bonus : page web** · le premier libre

  - `product-service/src/main/resources/static/index.html` en HTML, CSS et JS simples : liste des produits, panier, commande et notifications. Ajouter une route `/` dans l'Ingress.
- [ ] **T5.7 – Bonus : cloud** · seulement si tout le reste est fait

  - Déployer les mêmes manifests sur GKE (crédits Google labs).

---

## Notes de blocage

<!-- Format : - T<id> (date, qui) : description du blocage et piste -->
- T4.1 (14/12, Yahn) : fait sur le PC de Yahn (nœud `Ready`, ingress-nginx `Running`). Reste le PC de la binôme. Deux pièges rencontrés :
  - le Calico v3.32 de minikube reste en `CreateContainerError` (« mkdir /sys/kernel/security: read-only file system ») sous Docker Desktop/WSL2. Correctif, à refaire après chaque `minikube delete` :
    `kubectl patch ds calico-node -n kube-system --type=json -p '[{"op":"remove","path":"/spec/template/spec/containers/0/volumeMounts/7"},{"op":"remove","path":"/spec/template/spec/volumes/6"}]'` (vérifier d'abord que ces index correspondent bien au volume `sys-kernel-security`) ;
  - Avast (analyse HTTPS) bloque Gradle et `kubectl` (« certificate signed by unknown authority ») : ajouter une exception pour 127.0.0.1 ou désactiver l'analyse HTTPS.
- T4.5 (15/12, Yahn) : résolu. Au premier déploiement, les pods `postgres` et `redis` sont restés plus de 7 min en `ContainerCreating` (téléchargement très lent depuis Docker Hub), et les 3 services en `CrashLoopBackOff` parce que PostgreSQL n'était pas là. Correctif :
  `docker pull postgres:16-alpine` et `docker pull redis:7-alpine` sur le PC, puis `minikube image load postgres:16-alpine` et `minikube image load redis:7-alpine`. Une fois postgres `Running` : `kubectl rollout restart deployment -n ecommerce` pour relancer les services sans attendre.

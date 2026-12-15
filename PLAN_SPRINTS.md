# Plan du projet – Mini e-commerce distribué

> Rendu (Master MLSD) : **27 décembre 2026**, par mail à l'enseignant.
> À rendre : mini-rapport avec captures d'écran, captures **individuelles** des Google labs, et lien du repo GitHub.
> Détail des tâches : [TASKS.md](TASKS.md) · Conventions Git : [CONTRIBUTING.md](CONTRIBUTING.md)

## 1. Ce que demande le sujet

Le barème est progressif. Plus on intègre de technologies, mieux c'est noté : c'est le **premier critère**, devant le code, les fonctionnalités et la présentation.

| Palier | Exigence | Sprint |
|---|---|---|
| 10/20 | 1 service + Dockerfile + image sur **Docker Hub** + **Deployment** et **Service** Kubernetes | 3 et 4 |
| 12/20 | Gateway : **Ingress** Kubernetes | 4 |
| 14/20 | 2e service qui communique en REST ou **gRPC (bonus)** | 2 |
| (vers 16) | 3e service qui communique par **événements via Redis** | 2 |
| 16/20 | Base de données (in-memory d'abord, puis PostgreSQL) | 3 |
| 18/20 | Sécurité : **RBAC**, NetworkPolicies, Secrets, registry | 5 |
| 20/20 | Déploiement cloud (bonus) | si on a le temps |

**Choix de la binôme :**
- **Pas de service mesh (Istio) ni de Kafka.** La gateway est l'Ingress NGINX de minikube, la sécurité passe par les outils natifs de Kubernetes, et les événements passent par Redis (imposé par le sujet).
- **Kubernetes est regroupé à la fin.** On termine d'abord toute l'application en local (gRPC, Redis, PostgreSQL, docker-compose), puis on la déploie d'un bloc dans minikube.

## 2. Architecture

```
                       Client (Postman / page HTML)
                                  │
                       ┌──────────▼───────────┐
                       │  Ingress (gateway)   │   Kubernetes (Sprint 4)
                       └───┬──────────────┬───┘
            /api/products  │              │  /api/orders
                 ┌─────────▼───┐   gRPC   ┌▼────────────┐
                 │  product-   │◄─────────│   order-    │
                 │  service    │GetProduct│  service    │
                 │ REST + gRPC │Decrease- │   REST      │
                 │   :8081     │  Stock   │   :8082     │
                 └──────┬──────┘          └──┬───────┬──┘
                        │                    │       │ publie ORDER_CREATED
                   PostgreSQL           PostgreSQL   ▼
                   (productdb)          (orderdb) ┌───────┐
                                                  │ Redis │  canal "orders"
                                                  └───┬───┘
                                                      │ s'abonne
                                           ┌──────────▼──────────┐
                                           │notification-service │
                                           │  REST  :8083        │──► PostgreSQL (notificationdb)
                                           └─────────────────────┘
```

| Service | Rôle | État |
|---|---|---|
| **product-service** | Catalogue et stock. API REST, puis serveur gRPC | ✅ REST et serveur gRPC |
| **order-service** | Commandes. API REST, client gRPC vers product-service, publie les événements Redis | ✅ REST, client gRPC et publication Redis |
| **notification-service** | Écoute les événements Redis, enregistre et affiche les notifications | ✅ abonné Redis et API REST |

## 3. Équipe et organisation

| Piste | Qui | Contenu |
|---|---|---|
| **A** | Yahn (avec l'agent de code) | gRPC, Dockerfiles, Docker Hub, manifests et Ingress Kubernetes, NetworkPolicies |
| **B** | binôme | Redis, notification-service, PostgreSQL, docker-compose, Redis/Postgres dans K8s, RBAC |

- Les deux pistes avancent **en parallèle**, sur des fichiers différents.
- **Point rapide** (message ou appel de 10 min) chaque soir : fait, à faire, bloqué.
- **Fin de sprint** : démo de ce qui marche, captures d'écran dans `docs/screenshots/`, et un mot sur ce qu'on change.
- Le travail suit le cycle **une branche par tâche → PR → relecture par l'autre → merge** (voir [CONTRIBUTING.md](CONTRIBUTING.md)).

## 4. Calendrier

| Sprint | Dates | Objectif | Démo de fin de sprint |
|---|---|---|---|
| 1 ✅ | 13/12 | Découper le monolithe en product-service et order-service | CRUD produits et commandes en local |
| 2 ✅ | 14 → 18/12 | **gRPC** (piste A) et **Redis + notification-service** (piste B) | Une commande baisse le stock via gRPC et crée une notification via Redis |
| 3 ✅ | 19 → 21/12 | **PostgreSQL**, **Docker**, docker-compose, Docker Hub | `docker compose up` lance toute l'application |
| 4 🔄 | 22 → 24/12 | **Kubernetes** : manifests, Redis et Postgres dans le cluster, Ingress (manifests écrits le 15/12, test sur minikube à faire) | Le même scénario via l'Ingress de minikube |
| 5 | 25 → 27/12 | **Sécurité** (RBAC, NetworkPolicies, images), README, **rapport et envoi** | Rendu envoyé |

⚠️ Installez minikube (T4.1) **dès maintenant**, en arrière-plan. Kubernetes arrive tard dans le calendrier : un souci d'installation ne doit pas bloquer le Sprint 4.

## 5. Definition of Done

Une tâche est terminée quand :
1. tous les points « Fini quand » de [TASKS.md](TASKS.md) sont vérifiés ;
2. `./gradlew build` passe (tests compris) pour chaque service modifié ;
3. la PR a été relue par l'autre membre, puis mergée sur `main` ;
4. les captures 📸 demandées sont dans `docs/screenshots/`, et le README est à jour si besoin.

## 6. Risques

| Risque | Parade |
|---|---|
| Kubernetes en fin de projet, et peu de marge en cas de souci | Installer minikube dès le début (T4.1) ; docker-compose sert de solution de secours pour la démo |
| Fêtes de fin d'année | Chaque sprint laisse une version qui fonctionne et qui peut être rendue |
| Stock décrémenté à moitié si un article échoue | On vérifie tout avant de décrémenter (T2.4) ; on citera le pattern Saga comme limite dans le rapport |
| NetworkPolicies ignorées par minikube | Démarrer minikube avec `--cni=calico` (T4.1) |
| Oublier les captures Google labs individuelles | Chacun les fait dès maintenant |

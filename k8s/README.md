# Déploiement Kubernetes (minikube)

Tout ce qu'il faut pour déployer l'application dans minikube et la tester.
Les images sont déjà sur Docker Hub (`yahnht/<service>:1.0`) : **pas besoin de les construire**.

## Organisation du dossier

```
k8s/
├── kustomization.yaml          point d'entrée : liste tout ce qui est appliqué par `kubectl apply -k k8s/`
├── namespace.yaml              namespace "ecommerce"
├── infra/
│   ├── postgres/               base de données (1 instance, 3 bases : productdb, orderdb, notificationdb)
│   │   ├── configmap-init.yaml       script de création des 3 bases
│   │   ├── pvc.yaml                  volume persistant de 1 Gi
│   │   ├── deployment.yaml
│   │   ├── service.yaml              → postgres:5432
│   │   └── postgres-secret.example.yaml   modèle du Secret (le vrai n'est jamais commité)
│   └── redis/                  bus d'événements (canal "orders")
│       ├── deployment.yaml
│       └── service.yaml              → redis:6379
├── apps/                       les 3 microservices (Deployment + Service chacun)
│   ├── product-service/        → product-service:8080 (REST) et :9090 (gRPC)
│   ├── order-service/          → order-service:8080
│   └── notification-service/   → notification-service:8080
└── ingress/
    └── ingress.yaml            gateway : /api/products, /api/orders, /api/notifications
```

Ce qui est commun aux 3 microservices :
- profil Spring `postgres` ;
- identifiants de la base lus dans le Secret `postgres-secret` ;
- sondes sur `/actuator/health/{liveness,readiness}` ;
- mémoire : 256 Mi demandés, 512 Mi au maximum.

## 1. Prérequis (T4.1)

```bash
minikube start --driver=docker --cni=calico --memory=6144 --cpus=4
minikube addons enable ingress
kubectl get nodes                          # STATUS = Ready
kubectl get pods -n ingress-nginx          # le controller doit être Running
```
⚠️ Problèmes connus (Calico sous WSL2, Avast) : voir les **Notes de blocage** en bas de [TASKS.md](../TASKS.md).

## 2. Déployer

Toutes les commandes se lancent **depuis la racine du repo**.

```bash
# a. Le namespace
kubectl apply -f k8s/namespace.yaml

# b. Le Secret PostgreSQL (choisir un vrai mot de passe ; il n'est jamais commité)
kubectl create secret generic postgres-secret -n ecommerce \
  --from-literal=DB_USER=mlsd \
  --from-literal=DB_PASSWORD=<un-mot-de-passe>

# c. Tout le reste
kubectl apply -k k8s/

# d. Attendre que tout soit prêt (1 à 3 min : téléchargement des images, puis démarrage de Spring)
kubectl get pods -n ecommerce -w           # Ctrl+C quand les 5 pods sont 1/1 Running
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

## 3. Tester via l'Ingress (scénario T4.5)

Dans un **terminal dédié, à laisser ouvert** (il peut demander le mot de passe administrateur) :
```bash
minikube tunnel
```

Dans un autre terminal :
```bash
# Les 3 produits de démo
curl http://127.0.0.1/api/products

# Une commande : 2 claviers (produit 1)
curl -X POST http://127.0.0.1/api/orders -H "Content-Type: application/json" \
  -d '{"customerEmail":"alice@test.fr","items":[{"productId":1,"quantity":2}]}'
# → 201, status CONFIRMED, total 179.98

# Le stock du produit 1 est passé de 15 à 13 (appel gRPC order → product)
curl http://127.0.0.1/api/products/1

# La notification a été créée (événement Redis order → notification)
curl http://127.0.0.1/api/notifications

# Erreurs : stock insuffisant → 409, produit inconnu → 404
curl -X POST http://127.0.0.1/api/orders -H "Content-Type: application/json" \
  -d '{"customerEmail":"alice@test.fr","items":[{"productId":3,"quantity":999}]}'
```
Sous **PowerShell**, utiliser `curl.exe` au lieu de `curl`. Pour le JSON, le plus simple est de passer par un fichier : `curl.exe ... -d "@commande.json"`.

Ensuite, vérifier que les données **survivent à un redémarrage** :
```bash
kubectl rollout restart deployment -n ecommerce
kubectl get pods -n ecommerce -w           # attendre le retour à 1/1 Running
curl http://127.0.0.1/api/orders           # la commande est toujours là
```

📸 Faire une capture à chaque étape (pods Running, chaque `curl`) dans `docs/screenshots/`, pour le rapport.

## 4. En cas de problème

| Symptôme (`kubectl get pods -n ecommerce`) | Cause probable | Que faire |
|---|---|---|
| `CreateContainerConfigError` | Le Secret `postgres-secret` n'existe pas | Étape 2.b, puis `kubectl rollout restart deployment -n ecommerce` |
| `ImagePullBackOff` | Pas d'accès à Docker Hub (réseau, antivirus) | `kubectl describe pod <pod> -n ecommerce`. En secours : `minikube image load yahnht/<service>:1.0` après un `docker pull` |
| `ContainerCreating` pendant plus de 5 min (`kubectl describe pod` : « Pulling image ») | Téléchargement très lent depuis Docker Hub | `docker pull <image>` sur le PC, puis `minikube image load <image>` (ex. `postgres:16-alpine`, `redis:7-alpine`) |
| Les 3 services en `CrashLoopBackOff` alors que postgres vient de passer `Running` | Ils ont démarré avant la base | `kubectl rollout restart deployment -n ecommerce` |
| `0/1 Running` pendant plus de 3 min | Spring ne démarre pas, ou n'arrive pas à joindre Postgres/Redis | `kubectl logs deploy/<service> -n ecommerce` |
| `CrashLoopBackOff` sur postgres | Volume créé avec un autre mot de passe | `kubectl delete -k k8s/`, puis `kubectl delete pvc postgres-data -n ecommerce`, puis on recommence |
| `curl 127.0.0.1` ne répond pas | `minikube tunnel` n'est pas lancé | Le lancer dans un terminal à part |

Commandes utiles :
```bash
kubectl logs -f deploy/order-service -n ecommerce          # logs en direct
kubectl exec -it deploy/postgres -n ecommerce -- psql -U mlsd -l    # les 3 bases (T4.3)
kubectl exec -it deploy/redis -n ecommerce -- redis-cli SUBSCRIBE orders   # voir passer les événements
```

## 5. Tout supprimer

```bash
kubectl delete namespace ecommerce          # supprime tout, données comprises
```

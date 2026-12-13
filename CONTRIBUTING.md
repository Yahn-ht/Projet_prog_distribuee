# Conventions de travail

Ces règles s'appliquent à toute la binôme **et** à l'agent de code (Claude Code).

## 1. Messages de commit : Conventional Commits

```
<type>(<scope>): <résumé à l'impératif, en minuscules, sans point final>

[corps optionnel : le pourquoi, pas le comment]

Refs: T<numéro>
```

### Types
| Type | Quand l'utiliser |
|---|---|
| `feat` | Nouvelle fonctionnalité (endpoint, service, appel gRPC…) |
| `fix` | Correction de bug |
| `refactor` | Changement de code sans changement de comportement |
| `test` | Ajout ou modification de tests |
| `build` | Gradle, Dockerfile, dépendances |
| `deploy` | Manifests Kubernetes, scripts de déploiement |
| `docs` | README, rapport, plan, captures |
| `chore` | Divers (gitignore, renommages, nettoyage) |

### Scopes
`product`, `order`, `notification`, `proto`, `docker`, `k8s`, `redis`, `db`, `docs`, `repo`

### Règles
- Résumé de **72 caractères maximum**, en français, à l'impératif (« ajoute », « corrige »).
- **Un commit = une intention.** On ne mélange pas un refactor et une fonctionnalité.
- Footer `Refs: T<id>` qui renvoie à la tâche de [TASKS.md](TASKS.md).
- **Aucune ligne `Co-Authored-By`** ni aucune mention d'un outil d'IA dans les messages de commit. Les auteurs sont uniquement les membres de la binôme.
- Jamais de secrets (mots de passe, tokens Docker Hub) dans un commit.

### Exemples
```
feat(product): expose le service gRPC DecreaseStock

Refs: T2.2
```
```
deploy(k8s): ajoute l'ingress pour les 3 services

Refs: T4.4
```
```
fix(order): renvoie 409 quand le stock est insuffisant

Refs: T2.5
```

## 2. Branches

- `main` : toujours déployable. **Pas de push direct**, uniquement des PR.
- Une branche par tâche : `<type>/T<id>-<description-courte>`
  - ex. `feat/T2.2-grpc-server`, `deploy/T4.4-ingress`
- On part **toujours** d'un `main` à jour, et on supprime la branche après le merge.

## 3. Pull Requests

- Titre identique au format du commit principal : `feat(order): client gRPC vers product-service (T2.3)`.
- Description : ce qui change, comment tester (commande `curl` ou `kubectl`), capture si c'est visible.
- **Relue par l'autre membre** avant le merge. Choisir **« Squash and merge »** quand la PR contient une seule tâche, et **« Create a merge commit »** quand elle en regroupe plusieurs (pour garder un commit par tâche).
- Cocher la tâche dans [TASKS.md](TASKS.md) dans la même PR.

## 4. Le cycle complet d'une tâche

```bash
git checkout main
git pull                                    # récupérer le travail de l'autre
git checkout -b feat/T2.7-notification-service
# ... coder, puis ./gradlew build dans le service modifié ...
git add notification-service TASKS.md
git commit                                  # message au format ci-dessus
git push -u origin feat/T2.7-notification-service
# puis, sur GitHub : « Compare & pull request » vers main, et demander la relecture à l'autre
```

Si `main` a avancé pendant que tu travaillais : `git checkout main && git pull && git checkout <ta-branche> && git merge main`, puis tu règles les conflits éventuels.

## 5. Versions des images Docker

`<DOCKERHUB_USER>/<service>:<version>`, par exemple `monuser/product-service:1.0`.
On augmente la version à chaque changement déployé. Pas de `latest` dans les manifests K8s.

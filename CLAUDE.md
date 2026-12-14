# Instructions pour l'agent de code

Projet e-commerce distribué en binôme (Master MLSD), rendu le 27/12/2026. Fichier personnel (ignoré par Git).

- Backlog : [TASKS.md](TASKS.md). L'agent travaille sur la **piste A** (Yahn) ; la piste B est celle de la binôme, ne pas y toucher sans demande. Respecter les dépendances, passer la tâche à `[~]` avant de la commencer, et à `[x]` une fois tous ses points « Fini quand » vérifiés.
- Architecture, calendrier et paliers du barème : [PLAN_SPRINTS.md](PLAN_SPRINTS.md). Les décisions techniques (versions, ports, profils) sont en tête de TASKS.md.
- Conventions de commit, de branche et de PR : [CONTRIBUTING.md](CONTRIBUTING.md).
- **Ne jamais ajouter de ligne `Co-Authored-By` ni de mention d'IA dans les messages de commit ou de PR.**
- Kubernetes est regroupé en fin de projet (Sprints 4 et 5). Pas de service mesh (Istio) ni de Kafka : la gateway est l'Ingress NGINX, et les événements passent par Redis.
- Tests des controllers en MockMvc standalone. Vérifier avec `./gradlew build` dans chaque service modifié, et arrêter les services lancés pour les tests.
- Répondre et rédiger en français.

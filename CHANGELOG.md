# Changelog

Toutes les modifications notables du backend sont documentées dans ce fichier.
Le format suit [Keep a Changelog](https://keepachangelog.com/fr/1.1.0/) et le projet respecte le [versionnage sémantique](https://semver.org/lang/fr/).

## [1.1.0] - 2026-12-10

### Ajouté
- Export CSV de la liste des incidents : `GET /api/incidents/export` (#6 du backlog)
- `Dockerfile` : image d'exécution basée sur JRE 25 Alpine
- Publication de l'image sur GHCR depuis le pipeline (`latest` + SHA du commit)
- Chart Helm `helm/incidents-backend` : Deployment, Service, ConfigMap, Secret, Ingress
- Déploiement sur AKS avec ingress-nginx

### Modifié
- Le backend tourne avec un seul réplica (données en mémoire)

## [1.0.0] - 2026-12-10

### Ajouté
- Pipeline GitHub Actions : build et tests à chaque push et Pull Request sur `main` et `develop`

### Corrigé
- Un incident `FERME` ne peut plus changer de statut (#5)
- Assigner un technicien ne rouvre plus un incident `RESOLU` ou `FERME` (#6)
- `mvnw` rendu exécutable pour le pipeline Linux

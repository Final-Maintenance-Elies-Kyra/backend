# Changelog

Toutes les modifications notables du backend sont documentées dans ce fichier.
Le format suit [Keep a Changelog](https://keepachangelog.com/fr/1.1.0/) et le projet respecte le [versionnage sémantique](https://semver.org/lang/fr/).

## [1.1.0] - 2026-12-12

### Ajouté
- Historique des changements de statut : `GET /api/incidents/{id}/historique` (#12)
- Export CSV de la liste des incidents : `GET /api/incidents/export`
- Assignation automatique d'un technicien disponible à la création d'un incident
- Statistiques par local
- `Dockerfile` : image d'exécution basée sur JRE 25 Alpine
- Publication de l'image sur GHCR depuis le pipeline (`latest` + SHA du commit)
- Scan de l'image avec Trivy dans le pipeline (#15)
- Couverture de code JaCoCo et analyse SonarCloud (#14)
- Workflow de release : image versionnée et GitHub Release sur un tag `v*` (#16)
- Chart Helm `helm/incidents-backend` : Deployment, Service, ConfigMap, Secret, Ingress
- Déploiement sur AKS avec ingress-nginx

### Modifié
- Réusinage de `assignerTechnicien()` : méthodes extraites, `System.out.println` retiré (#9)
- Réusinage de `calculerDelaiCibleHeures()` : constantes nommées au lieu de nombres magiques (#10)
- Le backend tourne avec un seul réplica (données en mémoire)
- Actions GitHub tierces fixées par SHA de commit

### Corrigé
- Un incident ne peut plus être créé avec un `posteId` inexistant : 404 (#4)
- Un `posteId` absent retourne 400 au lieu de 500 (#7)

### Sécurité
- Spring Boot 4.1.0 → 4.1.3 et `apk upgrade` dans l'image : corrige les failles HIGH/CRITICAL détectées par Trivy

## [1.0.0] - 2026-12-10

### Ajouté
- Pipeline GitHub Actions : build et tests à chaque push et Pull Request sur `main` et `develop`

### Corrigé
- Un incident `FERME` ne peut plus changer de statut (#5)
- Assigner un technicien ne rouvre plus un incident `RESOLU` ou `FERME` (#6)
- `mvnw` rendu exécutable pour le pipeline Linux

# incidents-labo-api — Backend

![Build](https://github.com/Final-Maintenance-Elies-Kyra/backend/actions/workflows/ci.yml/badge.svg)

API REST de signalement et de suivi des incidents sur les postes informatiques des locaux du Département d'informatique.

## Prérequis

- Java 25
- Pour le déploiement : Azure CLI, kubectl, Helm

## Démarrer en local

```bash
./mvnw spring-boot:run
```

L'API démarre sur `http://localhost:8080`. Documentation Swagger : `http://localhost:8080/swagger-ui.html`.

```bash
./mvnw test
```

## Architecture

| Package | Rôle |
|---|---|
| `model` | Entités du domaine (Local, Poste, Incident) |
| `repository` | Accès aux données, en mémoire (Map), avec données d'exemple préchargées |
| `service` | Logique métier et règles de validation |
| `controller` | Points d'entrée REST (`@RestController`) |
| `exception` | Exceptions métier et gestion centralisée des erreurs (`@RestControllerAdvice`) |

En production, une requête suit ce chemin :

```
Navigateur → Ingress (/api) → Service ClusterIP incidents-backend → Pod (conteneur Spring Boot)
```

## Pipeline CI/CD

Fichier `.github/workflows/ci.yml`, déclenché à chaque push et Pull Request sur `main` et `develop` :

1. Checkout du code
2. Installation de Java 25 (avec cache Maven)
3. `./mvnw -B clean verify` : compilation et tests
4. Construction de l'image Docker à partir du `.jar` déjà testé
5. Publication sur GHCR seulement hors Pull Request : `ghcr.io/final-maintenance-elies-kyra/incidents-labo-backend` (tags `latest` et SHA du commit)

Aucune Pull Request ne peut être fusionnée sans pipeline vert.

## Déploiement sur AKS

```bash
az aks get-credentials --resource-group rg-incidents --name aks-incidents
kubectl config set-context --current --namespace=incidents

helm upgrade --install ingress-nginx ingress-nginx \
  --repo https://kubernetes.github.io/ingress-nginx \
  --namespace ingress-nginx --create-namespace \
  --set 'controller.service.annotations.service\.beta\.kubernetes\.io/azure-dns-label-name=incidents-elies-kyra' \
  --set 'controller.service.annotations.service\.beta\.kubernetes\.io/azure-load-balancer-health-probe-request-path=/healthz'

helm upgrade --install incidents-backend helm/incidents-backend \
  --namespace incidents --set secret.apiAdminToken=<valeur> \
  --rollback-on-failure --timeout 5m
```

API publique : `http://incidents-elies-kyra.northcentralus.cloudapp.azure.com/api/locaux`

Le chart `helm/incidents-backend` contient un Deployment, un Service ClusterIP, un ConfigMap, un Secret et un Ingress (chemin `/api`).

Le backend tourne avec **un seul réplica** : les données sont gardées en mémoire, donc plusieurs Pods auraient chacun leurs propres données.

## Bogues corrigés

| Issue | Problème | Correction | Test |
|---|---|---|---|
| #5 | Un incident `FERME` pouvait changer de statut | Clause de garde dans `changerStatut()` : `IllegalStateException` (409) | `changerStatut_incidentDejaFerme_lanceIllegalStateException` |
| #6 | `assignerTechnicien()` remettait un incident `RESOLU` ou `FERME` à `ASSIGNE` | Clause de garde au début de la méthode : `IllegalStateException` (409) | `assignerTechnicien_incidentTermine_lanceIllegalStateException` (paramétré : `RESOLU`, `FERME`) |

## Fonctionnalités ajoutées

### Export CSV des incidents — MINEUR

`GET /api/incidents/export` télécharge la liste des incidents au format CSV (`incidents.csv`).

- Colonnes : `id, description, priorite, statut, posteId, dateSignalement, technicienAssigne`
- La description est entre guillemets (une virgule dans le texte ne coupe pas la colonne)
- Un technicien absent donne une colonne vide
- Tests : `IncidentServiceExportTest`

SemVer **MINEUR** : nouvel endpoint, aucun endpoint existant modifié (ajout rétrocompatible).

## Versions

Voir [CHANGELOG.md](CHANGELOG.md).

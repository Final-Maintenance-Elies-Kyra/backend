# incidents-labo-api — Backend

![Build](https://github.com/Final-Maintenance-Elies-Kyra/backend/actions/workflows/ci.yml/badge.svg)
[![Quality Gate](https://sonarcloud.io/api/project_badges/measure?project=Final-Maintenance-Elies-Kyra_backend&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=Final-Maintenance-Elies-Kyra_backend)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=Final-Maintenance-Elies-Kyra_backend&metric=coverage)](https://sonarcloud.io/summary/new_code?id=Final-Maintenance-Elies-Kyra_backend)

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
./mvnw test      # tests unitaires et d'intégration
./mvnw verify    # tests + rapport de couverture JaCoCo (target/site/jacoco/index.html)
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

1. Checkout du code (historique complet, pour SonarCloud)
2. Installation de Java 25 (avec cache Maven)
3. `./mvnw -B clean verify` + analyse SonarCloud : compilation, tests, couverture JaCoCo, qualité du code
4. Construction de l'image Docker à partir du `.jar` déjà testé
5. Scan de l'image avec **Trivy** : le pipeline échoue s'il reste une faille `HIGH` ou `CRITICAL` qui a un correctif
6. Publication sur GHCR seulement hors Pull Request : `ghcr.io/final-maintenance-elies-kyra/incidents-labo-backend` (tags `latest` et SHA du commit)

Les actions tierces sont fixées par SHA de commit. Aucune Pull Request ne peut être fusionnée sans pipeline vert ni Quality Gate SonarCloud réussi.

### Release

Fichier `.github/workflows/release.yml`, déclenché par un tag `v*` (ex. `v1.1.0`) :

1. Build et tests
2. Publication de l'image versionnée sur GHCR (`incidents-labo-backend:v1.1.0`)
3. Création de la GitHub Release avec le `.jar` et les notes générées

```bash
git tag -a v1.1.0 -m "Version 1.1.0"
git push origin v1.1.0
```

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
| #4 | Un incident pouvait être créé avec un `posteId` qui n'existe pas | `creer()` vérifie le poste avec `PosteRepository` : `RessourceIntrouvableException` (404) | `creer_posteInexistant_lanceRessourceIntrouvableException`, `creationAvecPosteInexistant_retourne404` |
| #7 | Un `posteId` absent provoquait une `NullPointerException` (500) | `lirePosteId()` dans le contrôleur : le service répond `IllegalArgumentException` (400) | `creationSansPosteId_retourne400` |

## Code smells corrigés

| Issue | Smell | Réusinage | Tests de non-régression |
|---|---|---|---|
| #9 | *Long Method* : `assignerTechnicien()` mélangeait validation, mise en forme du nom, journalisation (`System.out.println`) et transition de statut | Extraction de `verifierAssignable()` et `formaterNom()`, chaîne `if/else` remplacée par un seul `if`, `println` retiré | `assignerTechnicien_nomMalEcrit_estMisEnForme`, `assignerTechnicien_incidentEnCours_gardeLeStatutEnCours` |
| #10 | *Magic Numbers* : facteurs et plafonds codés en dur dans `calculerDelaiCibleHeures()` | Constantes nommées (`PLAFOND_HAUTE_HEURES`, etc.) et `Math.min` à la place des `if` répétés | `calculerDelaiCibleHeures_prioriteMoyenne_estPlafonneA24Heures`, `calculerDelaiCibleHeures_prioriteBasse_estLaMoitieDesHeures` |

Smell identifié mais non réusiné : *Primitive Obsession* (priorité et statut en `String`). Le remplacer par des `enum` toucherait toutes les couches et le frontend ; c'est le prochain réusinage prévu.

## Sécurité

- Trivy a détecté des failles `HIGH`/`CRITICAL` dans l'image (Spring Framework, Tomcat, Jackson, paquets Alpine). Corrigé en passant à Spring Boot 4.1.3 et en ajoutant `apk upgrade` dans le `Dockerfile`.
- Le token d'administration est fourni par un Secret Kubernetes (`--set secret.apiAdminToken=...`), jamais écrit dans le dépôt.

## Fonctionnalités ajoutées

### Export CSV des incidents — MINEUR

`GET /api/incidents/export` télécharge la liste des incidents au format CSV (`incidents.csv`).

- Colonnes : `id, description, priorite, statut, posteId, dateSignalement, technicienAssigne`
- La description est entre guillemets (une virgule dans le texte ne coupe pas la colonne)
- Un technicien absent donne une colonne vide
- Tests : `IncidentServiceExportTest`

SemVer **MINEUR** : nouvel endpoint, aucun endpoint existant modifié (ajout rétrocompatible).

### Historique des changements de statut — MINEUR

`GET /api/incidents/{id}/historique` retourne la liste des transitions de statut d'un incident.

- Chaque entrée contient `ancienStatut`, `nouveauStatut` et `date` (horodatage)
- Une transition est enregistrée lors d'un changement de statut et lors d'une assignation qui fait passer l'incident de `OUVERT` à `ASSIGNE`
- Un incident sans changement retourne une liste vide ; un incident inexistant retourne 404
- Affiché dans la page de détail d'un incident (frontend)
- Test : `changerStatut_enregistreLaTransitionDansLHistorique`

SemVer **MINEUR** : nouvel endpoint, rétrocompatible.

## Versions

Voir [CHANGELOG.md](CHANGELOG.md).

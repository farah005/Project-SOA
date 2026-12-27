# Project-SOA

Plateforme de réservation de tours (vol + hôtel + paiement) en architecture orientée services. Elle se compose de quatre microservices REST développés avec [Quarkus](https://quarkus.io/) (Java 21) et d'un frontend React.

| Service | Rôle | Port | Ressources |
|---|---|---|---|
| `platform-api` | Réservation de tour : orchestrateur de la saga (vol → hôtel → paiement, avec compensation) | 8080 | `/api/v1/bookings`, `/api/v1/offers`, `/api/v1/sejours` |
| `paiement-service` | Comptes bancaires : dépôt, retrait, paiement et remboursement | 8081 | `/comptes`, `/api/v1/payments` |
| `hotel-service` | Chambres d'hôtel : réserver, libérer | 8082 | `/chambres`, `/api/v1/hotel-reservations` |
| `vol-service` | Vols : réserver, libérer des sièges | 8083 | `/vols`, `/api/v1/flight-reservations` |
| `frontend` | Interface web (React + Vite) | — | — |

Chaque service possède sa propre base H2, stockée dans un fichier (dossier `data/`, données conservées entre deux redémarrages), et peut être lancé séparément.

## Documentation du livrable

| Document | Contenu |
|---|---|
| [RUN.md](RUN.md) | **Procédure de mise en marche** de l'ensemble des microservices, tests et démonstration de panne |
| [docs/API_BONNES_PRATIQUES.md](docs/API_BONNES_PRATIQUES.md) | Bonnes pratiques, patterns et **codes HTTP** des APIs paiement, hôtel et vol |
| [docs/PATTERNS_SAGA.md](docs/PATTERNS_SAGA.md) | **Patterns du microservice de réservation de tour** : orchestration, compensation, tolérance aux pannes, idempotence, cohérence et réconciliation |
| Swagger UI / OpenAPI | Documentation OpenAPI générée par chaque service : `http://localhost:<port>/q/swagger-ui` et `http://localhost:<port>/q/openapi` |
| [docs/](docs/) | Documents de conception (PRD, design, conception technique, stack) |

## Prérequis

- Java 21
- Maven (ou le wrapper fourni `./mvnw`, rien à installer)
- Python 3 (test de bout en bout), Node.js (frontend, optionnel)

## Structure du projet

```
Project-SOA/
├── platform-api/       # orchestrateur de la saga (port 8080)
├── paiement-service/   # port 8081
├── hotel-service/      # port 8082
├── vol-service/        # port 8083
├── frontend/           # interface React
├── docs/               # documentation
├── docker-compose.yml
├── RUN.md              # procédure de démarrage
└── test_e2e.py         # test de bout en bout
```

## Lancer les services

La procédure complète, avec les variables d'environnement à définir, est dans [RUN.md](RUN.md). En résumé, dans quatre terminaux différents (sous Windows, utiliser `mvnw.cmd`) :

```shell
cd paiement-service && ./mvnw quarkus:dev
cd hotel-service    && ./mvnw quarkus:dev
cd vol-service      && ./mvnw quarkus:dev
cd platform-api     && ./mvnw quarkus:dev
```

Le mode dev active le rechargement à chaud. Pour chaque service, remplacer `<port>` par son port :

- Dev UI : `http://localhost:<port>/q/dev/`
- Swagger UI : `http://localhost:<port>/q/swagger-ui/`
- OpenAPI : `http://localhost:<port>/q/openapi`

> Les bases sont des fichiers H2 (dossier `data/` de chaque service) : les données sont conservées entre deux redémarrages. Pour repartir de zéro, arrêter les services et supprimer les dossiers `data`. Créez d'abord une donnée (compte, chambre ou vol) avant de tester les autres routes.

## paiement-service (port 8081)

**Compte** : `numero` (String, obligatoire, unique), `solde` (double, ≥ 0).
**Operation** (dépôt/retrait) : `{ "montant": <nombre > 0> }`

| Méthode | Endpoint | Description |
|---|---|---|
| GET | `/comptes` | Lister les comptes |
| GET | `/comptes/{numero}` | Consulter un compte |
| POST | `/comptes` | Créer un compte (400 si le numéro existe) |
| PUT | `/comptes/{numero}` | Modifier le solde |
| DELETE | `/comptes/{numero}` | Supprimer un compte |
| POST | `/comptes/{numero}/depot` | Créditer le compte |
| POST | `/comptes/{numero}/retrait` | Débiter le compte (400 si solde insuffisant) |

```shell
curl -X POST http://localhost:8081/comptes -H "Content-Type: application/json" -d '{"numero":"C001","solde":500}'
curl -X POST http://localhost:8081/comptes/C001/depot -H "Content-Type: application/json" -d '{"montant":100}'
curl -X POST http://localhost:8081/comptes/C001/retrait -H "Content-Type: application/json" -d '{"montant":50}'
```

## hotel-service (port 8082)

**Chambre** : `type` (String, obligatoire : SINGLE, DOUBLE, SUITE…), `capacite` (int, ≥ 1), `nombreDispo` (int, ≥ 0).
**Quantite** (réserver/libérer) : `{ "nombre": <entier ≥ 1> }`

| Méthode | Endpoint | Description |
|---|---|---|
| GET | `/chambres` | Lister les chambres |
| GET | `/chambres/{id}` | Consulter une chambre |
| POST | `/chambres` | Créer une chambre |
| PUT | `/chambres/{id}` | Modifier une chambre |
| DELETE | `/chambres/{id}` | Supprimer une chambre |
| POST | `/chambres/{id}/reserver` | Réserver (400 si stock insuffisant) |
| POST | `/chambres/{id}/liberer` | Libérer (remise en stock) |

```shell
curl -X POST http://localhost:8082/chambres -H "Content-Type: application/json" -d '{"type":"DOUBLE","capacite":2,"nombreDispo":10}'
curl -X POST http://localhost:8082/chambres/1/reserver -H "Content-Type: application/json" -d '{"nombre":2}'
curl -X POST http://localhost:8082/chambres/1/liberer -H "Content-Type: application/json" -d '{"nombre":1}'
```

## vol-service (port 8083)

**Vol** : `numero` (String, obligatoire, unique), `siegesDispo` (int, ≥ 0).
**Quantite** (réserver/libérer) : `{ "nombre": <entier ≥ 1> }`

| Méthode | Endpoint | Description |
|---|---|---|
| GET | `/vols` | Lister les vols |
| GET | `/vols/{numero}` | Consulter un vol |
| POST | `/vols` | Créer un vol (400 si le numéro existe) |
| PUT | `/vols/{numero}` | Modifier le nombre de sièges |
| DELETE | `/vols/{numero}` | Supprimer un vol |
| POST | `/vols/{numero}/reserver` | Réserver (400 si pas assez de sièges) |
| POST | `/vols/{numero}/liberer` | Libérer des sièges |

```shell
curl -X POST http://localhost:8083/vols -H "Content-Type: application/json" -d '{"numero":"TU123","siegesDispo":150}'
curl -X POST http://localhost:8083/vols/TU123/reserver -H "Content-Type: application/json" -d '{"nombre":3}'
curl -X POST http://localhost:8083/vols/TU123/liberer -H "Content-Type: application/json" -d '{"nombre":1}'
```

Les services hôtel et vol utilisent un verrou pessimiste (`PESSIMISTIC_WRITE`) pour éviter la sur-réservation lors d'appels simultanés.

## Construire et exécuter

Dans le dossier d'un service :

```shell
./mvnw package
java -jar target/quarkus-app/quarkus-run.jar
```

Pour un _über-jar_ : `./mvnw package -Dquarkus.package.jar.type=uber-jar`, puis `java -jar target/*-runner.jar`.

Exécutable natif (optionnel) : `./mvnw package -Dnative` (ajouter `-Dquarkus.native.container-build=true` sans GraalVM).

Tests : `./mvnw test`

## Technologies

- Quarkus (Java 21)
- Hibernate ORM with Panache
- Quarkus REST (Jackson)
- Hibernate Validator
- SmallRye OpenAPI / Swagger UI
- H2 (base stockée dans un fichier)

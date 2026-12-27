# Bonnes pratiques, patterns et codes HTTP des APIs

Ce document décrit les choix de conception des trois services « partenaires » : **paiement** (8081), **hôtel** (8082) et **vol** (8083). La documentation OpenAPI de chaque service est générée automatiquement par SmallRye OpenAPI :

| Service | Swagger UI | Fichier OpenAPI |
|---|---|---|
| paiement-service | http://localhost:8081/q/swagger-ui | http://localhost:8081/q/openapi |
| hotel-service | http://localhost:8082/q/swagger-ui | http://localhost:8082/q/openapi |
| vol-service | http://localhost:8083/q/swagger-ui | http://localhost:8083/q/openapi |
| platform-api | http://localhost:8080/q/swagger-ui | http://localhost:8080/q/openapi |

## 1. Deux familles d'endpoints par service

Chaque service expose deux types de ressources.

**a) API de gestion (CRUD)** : utilisée pour administrer les données.

| Service | Ressource | Exemples |
|---|---|---|
| paiement | `/comptes` | `GET /comptes`, `POST /comptes`, `POST /comptes/{numero}/depot`, `POST /comptes/{numero}/retrait` |
| hôtel | `/chambres` | `GET /chambres?page=0&size=5`, `POST /chambres`, `GET /chambres/repas` |
| vol | `/vols` | `GET /vols`, `POST /vols`, `POST /vols/{numero}/reserver` |

**b) API interne de réservation (utilisée par la saga)** : versionnée et réservée à `platform-api`.

| Service | Ressource | Réserver | Consulter | Annuler (compensation) |
|---|---|---|---|---|
| paiement | `/api/v1/payments/{ref}` | `PUT` | `GET` | `DELETE` (remboursement) |
| hôtel | `/api/v1/hotel-reservations/{ref}` | `PUT` | `GET` | `DELETE` (remise en stock) |
| vol | `/api/v1/flight-reservations/{ref}` | `PUT` | `GET` | `DELETE` (libération des sièges) |

## 2. Bonnes pratiques appliquées

### Ressources et verbes HTTP
- Noms de ressources au pluriel (`/comptes`, `/chambres`, `/vols`), identifiant dans le chemin (`/vols/{numero}`).
- Chaque verbe garde son sens : `GET` lit sans effet de bord, `POST` crée, `PUT` crée ou remplace à une adresse connue, `DELETE` supprime ou annule.
- Échanges en JSON (`application/json`).

### Versionnement
- Les APIs utilisées entre services sont préfixées par `/api/v1/`. Une future version incompatible pourra être publiée sous `/api/v2/` sans casser les clients existants.

### Idempotence (référence choisie par l'appelant)
- Pour réserver, l'appelant fournit la référence : `PUT /api/v1/hotel-reservations/{ref}`, où `ref` est l'identifiant de la réservation globale.
- Répéter le même `PUT` avec les mêmes données **ne réserve pas deux fois** : le service renvoie la réservation déjà créée. Un retry après un timeout est donc sans danger.
- Réutiliser la même référence avec des données différentes est refusé (**409**).
- Le `DELETE` (compensation) est aussi idempotent. Si l'annulation arrive **avant** la réservation (message en retard), la référence est mémorisée comme « libérée » : un `PUT` tardif avec cette référence est alors refusé. Aucune ressource ne reste bloquée.

### Concurrence
- Les opérations qui modifient un stock ou un solde prennent un **verrou pessimiste** (`PESSIMISTIC_WRITE`) sur la ligne concernée. Deux réservations simultanées ne peuvent pas vendre la dernière chambre, le dernier siège, ou débiter deux fois le même solde.
- Les montants utilisent `BigDecimal` (pas de `double`) pour éviter les erreurs d'arrondi.

### Validation des entrées
- Les corps de requête sont validés avec Bean Validation (`@NotBlank`, `@NotNull`, `@Positive`, `@Min`…). Une donnée invalide est rejetée avant tout traitement (**400**), avec la liste des champs en erreur.

### Format d'erreur uniforme (RFC 9457 « Problem Details »)
Toutes les erreurs ont le même format, avec le type `application/problem+json` :

```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "Not enough seats"
}
```

En cas d'erreur de validation, un champ `violations` liste `field` et `message` pour chaque champ incorrect.

### Sécurité des endpoints internes
- Les chemins `/api/...` des services partenaires exigent l'en-tête `X-Internal-Token`. Sans ce jeton, la réponse est **401** : un client externe ne peut pas réserver ou rembourser directement.
- Les secrets (jeton interne, mots de passe de démonstration) ne sont pas dans le code : ils viennent de variables d'environnement (voir `.env.example`).
- Côté `platform-api`, les réservations exigent une authentification. Un client ne voit que ses propres réservations : celles des autres sont signalées comme absentes (**404**) pour qu'on ne puisse pas deviner leurs identifiants.

### Pagination
- `GET /chambres?page=0&size=5` (hôtel) et `GET /api/v1/bookings?page=0&size=20` (plateforme) limitent la taille des réponses.

### Simulation de pannes (démonstration)
- Les services hôtel et vol exposent `PUT /simulation/{mode}`, avec les modes `NORMAL`, `REFUS` (409), `LENT` (5 s) et `INDISPONIBLE` (503). Cela permet de montrer la compensation et la tolérance aux pannes de la saga sans arrêter le service.

## 3. Codes HTTP utilisés

| Code | Signification | Exemples dans le projet |
|---|---|---|
| **200 OK** | Lecture ou mise à jour réussie | `GET /vols/TU1`, `PUT` d'une réservation déjà existante (rejeu idempotent), annulation réussie |
| **201 Created** | Ressource créée, avec en-tête `Location` | `POST /comptes`, `POST /chambres`, `POST /vols`, réservation confirmée par `platform-api` |
| **202 Accepted** | Traitement non terminé | Réservation en cours de compensation ou à réconcilier (`REQUIRES_RECONCILIATION`) |
| **204 No Content** | Succès sans corps | `DELETE /comptes/{numero}`, `DELETE /chambres/{id}`, compensation `DELETE /api/v1/.../{ref}` |
| **400 Bad Request** | Donnée invalide | Validation échouée, numéro de compte ou de vol déjà utilisé, solde insuffisant sur `/retrait`, plan de repas inconnu |
| **401 Unauthorized** | Non authentifié | Appel `/api/...` sans `X-Internal-Token`, appel de `platform-api` sans identifiants |
| **403 Forbidden** | Authentifié mais sans le rôle requis | Endpoint réservé à `ADMIN` (`/bookings/{id}/steps`, création de séjour) |
| **404 Not Found** | Ressource inconnue | Compte, chambre, vol ou référence de réservation inexistants |
| **409 Conflict** | Requête valide mais impossible dans l'état actuel | Plus de chambre ou de siège, capacité dépassée, fonds insuffisants pour un paiement, référence ou `Idempotency-Key` déjà utilisée avec d'autres données, compte d'un autre client, réservation échouée (`FAILED`) |
| **503 Service Unavailable** | Partenaire indisponible | Mode `INDISPONIBLE` de la simulation |

**400 ou 409 ?** On renvoie **400** quand la requête elle-même est incorrecte (format, champ manquant, valeur négative). On renvoie **409** quand la requête est correcte mais entre en conflit avec l'état de la ressource (stock épuisé, référence déjà prise). Ce choix permet à la saga de distinguer un refus métier définitif d'une erreur technique temporaire.

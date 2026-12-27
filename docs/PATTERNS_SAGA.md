# Patterns du microservice de réservation de tour (platform-api)

`platform-api` (port 8080) vend un tour complet : **vol + hôtel + paiement**. Ces trois ressources appartiennent à trois services différents, chacun avec sa propre base de données. Une transaction distribuée classique (2PC) n'est donc pas possible. Le projet utilise le pattern **Saga orchestrée avec compensation**.

Code principal : `platform-api/src/main/java/tn/soa/BookingService.java`.

## 1. Orchestration (et non chorégraphie)

Un seul composant, `BookingService`, pilote toute la réservation et appelle les services l'un après l'autre :

```
Client ──POST /api/v1/bookings──► platform-api (orchestrateur)
                                      │ 1. PUT /api/v1/flight-reservations/{id}  → vol-service
                                      │ 2. PUT /api/v1/hotel-reservations/{id}   → hotel-service
                                      │ 3. PUT /api/v1/payments/{id}             → paiement-service
                                      ▼
                                   CONFIRMED
```

- L'orchestrateur **possède le cycle de vie de la réservation**, mais jamais le stock ni l'argent. Chaque service reste maître de ses données.
- Avantage par rapport à la chorégraphie (échange d'événements entre services) : le déroulement est lisible à un seul endroit, facile à tester et à suivre.
- L'ordre est choisi pour limiter les risques : on **débite le client en dernier**, une fois le vol et l'hôtel obtenus.

## 2. Machine à états persistée

La réservation (`Booking`) passe par des états enregistrés en base **avant** chaque appel distant :

```
PENDING → RESERVING_FLIGHT → RESERVING_HOTEL → PAYMENT_PENDING → CONFIRMED
                     │                │                 │
                     └────────────────┴─────────────────┴──► COMPENSATING → FAILED
                                                                    │
                                                                    └──► REQUIRES_RECONCILIATION

CONFIRMED → CANCELLATION_PENDING → CANCELLED
                                 └► CANCELLATION_FAILED
```

- L'état `PENDING` est écrit **avant tout effet de bord**. Si `platform-api` tombe en plein milieu, on sait toujours où en était la réservation.
- Chaque étape est aussi journalisée dans `BookingStep` (`STARTED`, `SUCCEEDED`, `FAILED`, `COMPENSATED`), dans une transaction séparée. C'est la **trace d'audit** de la saga, consultable par un administrateur via `GET /api/v1/bookings/{id}/steps`.

## 3. Compensation

Si une étape échoue, les étapes déjà réalisées sont **annulées par une action inverse** :

| Étape réussie | Action de compensation |
|---|---|
| Paiement | `DELETE /api/v1/payments/{id}` → remboursement |
| Hôtel | `DELETE /api/v1/hotel-reservations/{id}` → chambre remise en stock |
| Vol | `DELETE /api/v1/flight-reservations/{id}` → sièges libérés |

- L'annulation se fait dans l'ordre inverse : paiement, puis hôtel, puis vol.
- Toutes les compensations sont **idempotentes** : on peut les rejouer sans risque. On peut même compenser une étape qui n'a jamais eu lieu (par exemple un paiement jamais tenté) : le service mémorise la référence comme libérée.
- La même logique sert à l'**annulation par le client** (`POST /api/v1/bookings/{id}/cancellation`), possible jusqu'à la date d'arrivée.

Exemple : l'hôtel refuse (plus de chambre). Le vol déjà réservé est libéré, le paiement n'est jamais tenté, et la réservation finit en `FAILED` (réponse **409**).

## 4. Garanties : idempotence de bout en bout

- **Côté client** : `POST /api/v1/bookings` exige l'en-tête `Idempotency-Key`. Si le client renvoie la même requête (double clic, coupure réseau), il reçoit la même réservation, sans double débit. La même clé avec une autre requête est refusée (**409**).
- **Côté partenaires** : l'identifiant de la réservation sert de référence pour les trois `PUT`. Un retry ne crée pas de doublon.
- Résultat : la réservation est traitée **une seule fois** (test `successIsExecutedOnce`).

## 5. Tolérance aux pannes (MicroProfile Fault Tolerance)

Configurés dans `FlightClient`, `HotelClient` et `PaymentClient`, ainsi que dans `application.properties` :

| Mécanisme | Réglage | Rôle |
|---|---|---|
| **Timeouts** | connexion 1 s, lecture 3 s | Ne jamais attendre indéfiniment un partenaire lent |
| **Retry** | 2 essais, sur les lectures (`GET`) uniquement | Les erreurs réseau passagères sont absorbées. On ne réessaie pas automatiquement les commandes. |
| **Circuit Breaker** | s'ouvre si 50 % d'échecs sur 8 appels, puis réessaie après 5 s | Arrêter d'appeler un service en panne et échouer vite |
| **Bulkhead** | 20 appels simultanés max par partenaire | Un partenaire lent ne bloque pas tous les threads de la plateforme |

**Un timeout n'est pas un échec.** Si le paiement ne répond pas à temps, il a peut-être été effectué. La saga ne suppose donc rien : elle compense (le remboursement idempotent fonctionne dans les deux cas) au lieu de laisser un débit sans réservation (test `paymentTimeoutIsCompensated`).

## 6. Cohérence finale et réconciliation

Il n'y a pas de cohérence immédiate entre les services, mais une **cohérence à terme** (eventual consistency) :

- Si une compensation échoue (partenaire injoignable), la réservation passe en `REQUIRES_RECONCILIATION` (ou `CANCELLATION_FAILED`). L'échec n'est jamais ignoré en silence.
- Une tâche planifiée `reconcile()` tourne **toutes les 30 secondes**. Elle reprend :
  - les réservations à réconcilier ;
  - les réservations bloquées depuis plus d'une minute dans un état intermédiaire, par exemple après un crash.
- Elle rejoue les compensations idempotentes jusqu'à atteindre un état final (`FAILED` ou `CANCELLED`). Le système **converge** donc vers un état cohérent : pas de siège, de chambre ou d'argent bloqué.

Démonstration (voir `RUN.md`, section « Outage check ») : arrêter `hotel-service`, puis réserver. Le résultat est `REQUIRES_RECONCILIATION`. Après redémarrage du service, la réservation passe en `FAILED` en moins d'une minute environ.

## 7. Concurrence

- Côté partenaires : verrous pessimistes sur le stock et le solde (voir [API_BONNES_PRATIQUES.md](API_BONNES_PRATIQUES.md)).
- Côté plateforme : la contrainte d'unicité sur (`owner`, `Idempotency-Key`) empêche deux traitements parallèles de la même requête. Un `@Version` (verrou optimiste) rejette deux annulations simultanées.

## 8. Preuves : tests automatisés

`platform-api/src/test/java/tn/soa/BookingSagaTest.java` vérifie les scénarios clés avec des partenaires simulés :

| Test | Scénario vérifié |
|---|---|
| `successIsExecutedOnce` | Réservation confirmée, et rejouée sans doublon grâce à l'`Idempotency-Key` |
| `hotelRejectionReleasesFlightAndSkipsPayment` | Refus de l'hôtel : le vol est libéré et le paiement n'est pas tenté |
| `paymentTimeoutIsCompensated` | Timeout du paiement : tout est compensé |
| `failedCompensationNeedsReconciliation` | Compensation impossible : état `REQUIRES_RECONCILIATION` |
| `anonymousIsRejected` | Appel sans authentification refusé |

Lancer les tests : `cd platform-api && ./mvnw test`. Le test de bout en bout avec les 4 services démarrés se lance avec `python test_e2e.py`.

# Technical Design Document (TDD)
## Travel Reservation Platform

- **Version:** 1.0
- **Status:** Proposed design; verify against repository source before coding.
- **Runtime baseline:** Java 21+, Quarkus 3.x, Quarkus REST.

## 1. Design principles

1. Each microservice owns its data and business invariants.
2. Services communicate through documented HTTP/JSON contracts, not shared tables or shared persistence entities.
3. Domain logic lives in application/domain services, not REST resource classes.
4. API DTOs are separate from persistence entities.
5. The platform orchestrates a booking saga; it does not pretend to provide a distributed ACID transaction.
6. All remote calls have explicit timeouts and observable outcomes.
7. Every non-idempotent workflow entry point supports an idempotency key.
8. Errors use a consistent RFC 9457 Problem Details representation.

## 2. Logical architecture

```mermaid
flowchart TB
  Browser[Web client] --> API[Platform API / Booking Orchestrator]
  API --> VOL[vol-service]
  API --> HOTEL[hotel-service]
  API --> PAY[paiement-service]
  VOL --> DBV[(Flight database)]
  HOTEL --> DBH[(Hotel database)]
  PAY --> DBP[(Payment database)]
  API --> DBA[(Booking / Saga database)]
  API --> KC[Keycloak OIDC]
  VOL --> KC
  HOTEL --> KC
  PAY --> KC
  API --> OTEL[OpenTelemetry Collector]
  VOL --> OTEL
  HOTEL --> OTEL
  PAY --> OTEL
```

The diagram adds a **platform API / booking orchestrator** as an application component. It is not one of the three existing domain microservices and must not absorb their inventory or payment responsibilities. If the project rubric strictly limits deployable services to three, host the orchestration layer in the existing platform/frontend backend or an explicitly approved composition module.

## 3. Service responsibilities and ownership

### `vol-service`
Owns flights, seat inventory, flight reservations and release/cancellation of reservations. It validates flight rules and prevents negative/overbooked seat inventory.

### `hotel-service`
Owns hotels, rooms, room capacity/availability, hotel reservations and release/cancellation. It validates stay dates and prevents overlapping/over-capacity reservations.

### `paiement-service`
Owns payment accounts (as already implemented), account balances/ledger operations and payment records. It validates sufficient funds and prevents duplicate debits. Prefer a payment operation tied to a booking reference rather than exposing generic withdraw as the only integration API.

### Booking orchestrator
Owns booking lifecycle, quote snapshot, saga state, idempotency records and references to partner reservations/payment. It does not own flight seats, hotel room inventory or account balances.

## 4. Proposed booking data model

### Booking
- `id`: UUID
- `bookingReference`: unique human-readable reference
- `customerId`: subject identifier from JWT
- `status`: enum
- `flightId`, `flightReservationId`
- `hotelId`, `roomId`, `hotelReservationId`
- `paymentId`
- `checkIn`, `checkOut`, `departureDate`
- `travelerCount`
- `currency`
- `flightAmount`, `hotelAmount`, `extrasAmount`, `totalAmount`: decimal
- `quoteExpiresAt`
- `createdAt`, `updatedAt`, `version`

### BookingStep / SagaStep
- `id`, `bookingId`, `stepType`
- `status`: `STARTED`, `SUCCEEDED`, `FAILED`, `COMPENSATED`, `UNKNOWN`
- `attemptCount`, `startedAt`, `completedAt`
- `remoteReference`, `errorCode`, `errorDetailSafe`
- unique constraint on `(bookingId, stepType)` where appropriate.

### IdempotencyRecord
- `key` (unique within customer + operation)
- `requestHash`
- `resourceId`
- `responseStatus`, `responseBody` or stable response reference
- `createdAt`, `expiresAt`

Use database constraints for uniqueness and optimistic locking. Do not persist card secrets. The initial account-balance model is a classroom simulation, not a PCI-compliant payment system.

## 5. Booking saga

```mermaid
sequenceDiagram
  actor C as Customer
  participant O as Booking Orchestrator
  participant F as vol-service
  participant H as hotel-service
  participant P as paiement-service
  C->>O: POST /api/v1/bookings + Idempotency-Key
  O->>O: Validate, create PENDING booking
  O->>F: Reserve flight
  F-->>O: Flight reservation reference
  O->>H: Reserve room
  H-->>O: Hotel reservation reference
  O->>P: Charge booking (idempotent)
  P-->>O: Payment reference
  O->>O: Mark CONFIRMED
  O-->>C: 201 Created + booking
```

Failure/compensation policy:
- Flight fails: mark `FAILED`; do not call hotel or payment.
- Hotel fails: release flight; if release fails, mark `REQUIRES_RECONCILIATION`.
- Payment fails: release hotel then flight; record each compensation result.
- Remote timeout after a command: mark step `UNKNOWN`, query by idempotency/business reference before retrying or compensating. A timeout does not prove the remote operation failed.
- Compensation itself is retried only with an idempotent release/refund operation and bounded policy.
- A background reconciliation job can inspect `UNKNOWN`, `COMPENSATING` and `REQUIRES_RECONCILIATION` bookings. This can initially be an internal scheduled task, not a fourth microservice.

## 6. Cancellation saga

1. Authorize owner/operator and validate state/policy.
2. Transition booking to `CANCELLATION_PENDING` using optimistic locking.
3. Request payment reversal/void if the payment service supports it.
4. Release hotel and flight reservations.
5. If all required actions succeed, set `CANCELLED`.
6. If any action fails or outcome is unknown, set `CANCELLATION_FAILED` or `REQUIRES_RECONCILIATION`; preserve step-level details.
7. Make the cancellation command idempotent.

The order of reversal and release must be explicitly decided based on the payment semantics. Do not invent a refund capability if the current payment service does not implement one; add it as a reviewed extension.

## 7. API design

Base path: `/api/v1`. JSON content type: `application/json`.

### Platform API (proposed)
| Method | URI | Purpose | Success |
|---|---|---|---|
| GET | `/offers` | Search combined offers | 200 |
| GET | `/offers/{offerId}` | Offer details | 200 |
| POST | `/quotes` | Calculate quote | 201 |
| POST | `/bookings` | Start booking saga | 201 or 202 |
| GET | `/bookings/{bookingId}` | Retrieve booking | 200 |
| GET | `/bookings` | Customer's bookings | 200 |
| POST | `/bookings/{bookingId}/cancellation` | Request cancellation | 202 |
| GET | `/bookings/{bookingId}/steps` | Operational step status (authorized) | 200 |

Return `201 Created` when booking resource is created synchronously and final outcome is known; return `202 Accepted` when workflow is still processing asynchronously. Do not return `200` for every outcome.

### Domain service API examples
Exact endpoints must be reconciled with existing code. Suggested resource style:

**Flight**
- `GET /api/v1/flights?origin=&destination=&date=&seats=`
- `GET /api/v1/flights/{flightId}`
- `POST /api/v1/flight-reservations`
- `GET /api/v1/flight-reservations/{reservationId}`
- `DELETE /api/v1/flight-reservations/{reservationId}` (idempotent release semantics)

**Hotel**
- `GET /api/v1/hotels?destination=`
- `GET /api/v1/rooms/availability?hotelId=&checkIn=&checkOut=&guests=`
- `POST /api/v1/hotel-reservations`
- `GET /api/v1/hotel-reservations/{reservationId}`
- `DELETE /api/v1/hotel-reservations/{reservationId}`

**Payment**
- `POST /api/v1/payments` (booking reference, account reference, amount, currency)
- `GET /api/v1/payments/{paymentId}`
- `POST /api/v1/payments/{paymentId}/reversals` only if implemented and approved
- Account operations remain protected and should not be exposed publicly without explicit authorization.

Use plural nouns for collections, resource identifiers in paths, query parameters for filtering, and HTTP methods for semantics. Avoid verb-heavy paths such as `/createFlight` or `/withdrawMoney` where a resource operation is more appropriate.

## 8. HTTP semantics and status codes

- `GET`: safe and idempotent.
- `POST`: create/command; not inherently idempotent; protect booking/payment commands with `Idempotency-Key`.
- `PUT`: full replacement and idempotent.
- `PATCH`: partial update; define semantics and concurrency rules.
- `DELETE`: idempotent intended effect; repeated release should not recreate or duplicate effects.
- `201 Created` + `Location` for created resources.
- `202 Accepted` for an accepted asynchronous workflow.
- `204 No Content` for successful deletion/release without body.
- `400` malformed/invalid request; `401` unauthenticated; `403` forbidden; `404` absent resource; `409` business conflict; `412` failed conditional request; `422` semantically invalid content if chosen consistently; `429` rate limit; `502` invalid upstream response; `503` unavailable; `504` upstream timeout.

Use `application/problem+json` and RFC 9457 fields: `type`, `title`, `status`, `detail`, `instance`, plus safe extension fields such as `code`, `correlationId`, and `violations`.

## 9. Validation and concurrency

- Jakarta Bean Validation on request DTOs (`@NotNull`, `@NotBlank`, `@Positive`, `@FutureOrPresent`, custom cross-field validators).
- Validate date ranges and traveler/room capacity in domain services too; API validation alone is insufficient.
- Use `BigDecimal` and explicit currency.
- Protect concurrent inventory updates with transactions and conditional updates/optimistic locking.
- Use `ETag` + `If-Match` for mutable resources where lost updates matter.
- Never trust a client-supplied total amount; calculate it server-side.

## 10. Interservice communication and resilience

Use Quarkus REST Client for typed HTTP clients. Configure each base URL externally. Propagate W3C trace context and a correlation ID.

Initial policy values are examples and must be tuned with tests:
- Connection timeout: 1 second.
- Read timeout: 2–3 seconds for local simulated providers.
- Retry: at most 1–2 retries for transient failures and only when operation is idempotent or has an idempotency key.
- Circuit breaker: open after a defined failure ratio/window; use a half-open probe.
- Bulkhead: limit concurrent calls to protect each service.
- Fallback: return a clear unavailable/pending response; never fabricate inventory or payment success.

Do not automatically retry a non-idempotent payment or reservation command without idempotency. A timeout can mean the remote service completed the operation but the response was lost.

## 11. Security model

- Keycloak as OIDC identity provider.
- Browser obtains an access token using an appropriate public-client flow (Authorization Code + PKCE).
- APIs validate JWT signature, issuer, audience, expiry and scopes/roles.
- Roles: `CUSTOMER`, `OPERATOR`, `ADMIN`.
- RBAC for broad permissions; ownership checks (relationship-based) for customer booking access; ABAC for contextual rules such as booking status, cancellation deadline and resource ownership.
- Service-to-service authentication uses confidential service identities/client credentials or another approved workload identity approach. Never forward a customer's token as a substitute for service identity without a deliberate token-exchange design.
- CORS allow only known frontend origins.
- Secrets via environment/secret manager; never commit credentials.
- Do not log access tokens, passwords, account secrets or sensitive payment data.

## 12. Testing strategy

- Unit: business rules, price calculation, state transitions, compensation decisions.
- Quarkus integration: `@QuarkusTest`, REST Assured, test database.
- Provider simulation: WireMock scenarios for success, 4xx rejection, 5xx, slow response, connection reset and malformed response.
- Contract: OpenAPI validation and compatibility checks.
- End-to-end: successful booking, every failure point, duplicate requests, concurrent inventory race, cancellation and reconciliation.
- Load: k6 search/read and booking traffic; measure p50/p95/p99, error rate and throughput.
- Security: no token, expired token, wrong role, customer accessing another customer's booking, CORS and input abuse.

## 13. Observability

- Structured JSON logs with `timestamp`, `level`, `service`, `traceId`, `spanId`, `correlationId`, `bookingId`, `operation`, `result`, `durationMs`, `errorCode`.
- OpenTelemetry traces across orchestrator and all three services.
- Metrics: request count, latency histogram, error count, upstream timeout count, circuit state, reservation conflicts, saga duration, compensation failures, idempotency hits.
- Never log full request bodies by default.
- Provide health/readiness endpoints; readiness must reflect critical dependencies appropriately without causing cascading failure.

## 14. Deployment topology

Local development with Docker Compose:
- `platform-api` (or approved orchestration host)
- `vol-service`
- `hotel-service`
- `paiement-service`
- separate database/container or isolated database/schema per service
- `keycloak`
- optional OpenTelemetry Collector and Jaeger/Tempo
- optional Prometheus/Grafana

H2 may remain for fast local tests if that is what the repository currently uses, but use a persistent relational database for realistic multi-service integration. Each service must have independent configuration and migrations.

## 15. Repository refactoring plan

1. Inspect source tree, current entities, resource paths, tests and Maven dependencies.
2. Record current API contracts before changing them.
3. Preserve domain behavior and existing data semantics.
4. Introduce DTOs and validation without breaking existing endpoints unnecessarily.
5. Move business rules from REST resources into application/domain services.
6. Add explicit reservation/payment state and idempotency.
7. Add REST Client interfaces and resilience configuration in orchestrator.
8. Add consistent Problem Details exception mapping.
9. Add OIDC security and authorization tests.
10. Add OpenAPI, WireMock tests, traces and Compose setup.
11. Update README and migration notes.

## 16. Technical decision records

- **ADR-001:** REST/JSON over HTTP for synchronous service communication, aligned with course and restfulapi.net.
- **ADR-002:** Saga orchestration for multi-service booking; no distributed database transaction.
- **ADR-003:** Each service owns its persistence.
- **ADR-004:** Keycloak OIDC/JWT for identity.
- **ADR-005:** RFC 9457 Problem Details for API errors.
- **ADR-006:** REST Client + MicroProfile/SmallRye Fault Tolerance for remote calls.
- **ADR-007:** WireMock for deterministic external-provider failure simulation.


## 17. Implemented design (v1.1) - overrides earlier sections where they differ
- Existing `/vols`, `/chambres`, `/comptes` endpoints are kept. New fields: flight `origine, destination, dateDepart, prix`; room `hotel, ville, prix` (per night); account `proprietaire`. Balances are now `BigDecimal`.
- Saga commands are `PUT`/`DELETE /api/v1/{flight-reservations|hotel-reservations|payments}/{bookingId}` (idempotent), protected by an internal token. `DELETE` on a payment is a refund (new capability, to be approved).
- Authentication is HTTP Basic with embedded demo users, not Keycloak/OIDC.
- The web client is one static HTML page, not React.
- Room stock is a count of rooms held; it is not managed per night.
- A failed booking returns 409, an unresolved one 202. Unresolved bookings are reconciled every 30 s.
- Cancellation is allowed before the check-in date with a full refund. It needs no Idempotency-Key.
- H2 files are used for persistence; no PostgreSQL or migration tool.

# Product Requirements Document (PRD)
## Travel Reservation Platform

- **Version:** 1.0
- **Status:** Initial product baseline
- **Domain:** Travel / Tour Operator
- **Architecture constraint:** Three existing microservices, refactored and integrated
- **Primary references:** `Project-SOA` repository; *Conception et implémentation des Web Services — Java 21 et Quarkus REST v2.0*; https://restfulapi.net/

## 1. Product vision

Build a web platform through which customers can discover travel offers, calculate a quote, reserve a flight and a hotel, pay for the reservation, and track or cancel it according to business rules.

The platform coordinates three independently deployable services already present in the student's repository:

1. `vol-service` — flight inventory and reservations.
2. `hotel-service` — hotel room inventory and reservations.
3. `paiement-service` — account and payment operations.

The product must demonstrate meaningful business orchestration across these services. It is not merely three CRUD applications displayed in one frontend.

## 2. Scope and important academic boundary

The course's Tour Operator assignment explicitly asks for two simulated independent external providers: hotel and flight. It does **not** require an external payment provider. This implementation keeps the student's payment microservice as an internal platform capability. The hotel and flight services can serve as the two provider simulators for the academic demonstration, provided their interfaces simulate independent provider behavior (success, rejection, latency, temporary unavailability).

Do not introduce a fourth business microservice or a payment-provider simulator unless the professor approves it. A frontend/BFF or orchestration module may be deployed as an application layer, but its responsibility and deployment boundary must be justified. Prefer a lightweight orchestration module in the platform backend initially; do not turn it into a shared database or a replacement for the three domain services.

## 3. Problem statement

Customers need a single coherent journey. A booking may require multiple dependent operations. Flight availability, hotel availability and payment can change independently; remote calls can fail, time out, or return an ambiguous result. The platform must preserve understandable reservation states and avoid duplicate charges or duplicate inventory reservations.

## 4. Goals and success criteria

- A customer can search and inspect available travel offers.
- The platform calculates a transparent quote using dates, travelers, selected flight, selected room and optional extras.
- A booking coordinates flight, hotel and payment services.
- The platform never confirms a booking unless all required steps have reached the defined success state.
- Failed workflows release successful earlier reservations where possible and record any compensation failure for reconciliation.
- Repeated booking/payment requests do not create duplicate business effects when the same idempotency key is used.
- APIs are documented with OpenAPI and return consistent errors.
- Automated tests cover normal, validation, conflict, timeout, provider failure and compensation scenarios.
- Logs and traces allow a developer to follow one booking across all three services.

## 5. Personas and actors

### Guest
Can browse public offers and inspect details. Must authenticate before creating a booking.

### Registered customer
Can manage their own profile/account as supported, create bookings, view only their bookings, request permitted cancellations, and view payment status.

### Administrator / operator
Can manage flight and hotel inventory, inspect bookings, and perform authorized operational actions. Administrative capabilities must be restricted by role and ownership/relationship rules.

### Service identity
Each microservice authenticates calls from other services. Internal service credentials must not be exposed to browsers.

## 6. Functional requirements

| ID | Requirement | Priority |
|---|---|---|
| FR-01 | Browse and search travel offers by destination, dates, traveler count and budget. | Must |
| FR-02 | View offer details, flight details, hotel/room details, conditions and availability. | Must |
| FR-03 | Calculate a quote from selected flight, room, dates, travelers and options. | Must |
| FR-04 | Validate input and re-check inventory immediately before reservation. | Must |
| FR-05 | Create a booking with a unique booking reference and an initial processing state. | Must |
| FR-06 | Reserve flight inventory through `vol-service`. | Must |
| FR-07 | Reserve hotel inventory through `hotel-service`. | Must |
| FR-08 | Execute payment through `paiement-service` after inventory reservations are successful. | Must |
| FR-09 | Confirm the booking only after all mandatory steps succeed. | Must |
| FR-10 | Compensate earlier successful operations when a later step fails. | Must |
| FR-11 | Retrieve booking details and status. | Must |
| FR-12 | Cancel a booking only when its state and policy allow it; release hotel/flight and apply payment refund/void policy. | Must |
| FR-13 | Prevent duplicate booking/payment effects with idempotency. | Must |
| FR-14 | Expose useful operational status and error explanations without leaking secrets or internal stack traces. | Must |
| FR-15 | Support operator inventory management and booking lookup. | Should |
| FR-16 | Provide pagination, sorting and filtering for collection endpoints. | Should |

## 7. Business rules

The exact monetary policy, cancellation windows and inventory rules are configurable project decisions. The following baseline is proposed and must be confirmed with the professor/product owner.

1. A booking requires one valid flight selection, one valid hotel/room selection, dates, traveler count and a customer identity.
2. Arrival/departure dates must be valid; checkout must be after check-in.
3. Traveler count must be positive and must not exceed the configured capacity of the selected room/offer.
4. Flight seats and room capacity must be checked at quote time and revalidated during booking.
5. A quote is indicative and may expire. The booking workflow must revalidate price and availability.
6. Money uses decimal arithmetic (`BigDecimal`), never floating-point arithmetic. Currency is explicit (initial default: TND for the Tunisian demo; do not assume all partner currencies are TND).
7. Booking states: `PENDING`, `RESERVING_FLIGHT`, `RESERVING_HOTEL`, `PAYMENT_PENDING`, `CONFIRMED`, `COMPENSATING`, `FAILED`, `CANCELLATION_PENDING`, `CANCELLED`, `CANCELLATION_FAILED`, `REQUIRES_RECONCILIATION`.
8. A booking is `CONFIRMED` only when flight, hotel and payment are all successful.
9. A failed step triggers compensating actions for completed steps in reverse order. Compensation is not a database rollback across services.
10. A payment operation must be idempotent by booking/payment reference. A repeated request with the same key returns the original result.
11. Cancellation is allowed only for eligible booking states and according to the configured cancellation policy.
12. Never mark a booking cancelled if inventory release or payment reversal failed. Use `CANCELLATION_FAILED` or `REQUIRES_RECONCILIATION`.
13. A booking's customer can view/cancel only their own booking; operators require explicit administrative permissions.
14. Inventory must not become negative. Concurrent reservations must be protected using transactional updates/optimistic locking or an equivalent atomic conditional update.

## 8. Main user journeys

### Journey A — Search and quote
1. Guest enters destination, dates and traveler count.
2. Platform retrieves candidate flight and hotel data.
3. Platform combines options into offers.
4. Customer opens an offer and requests a quote.
5. Platform returns itemized prices, currency, assumptions and quote expiry.

### Journey B — Booking orchestration
1. Authenticated customer submits booking request and `Idempotency-Key`.
2. Platform validates request and creates a `PENDING` booking record.
3. Platform reserves flight.
4. Platform reserves hotel.
5. Platform requests payment.
6. Platform marks booking `CONFIRMED` and returns `201 Created` with booking resource if every step succeeds.
7. On failure, platform compensates successful earlier steps and records the final state.

### Journey C — Booking retrieval
1. Customer requests their booking.
2. API authenticates and authorizes ownership.
3. API returns booking status, selected travel items, price breakdown and payment status.

### Journey D — Cancellation
1. Customer requests cancellation with idempotency key.
2. Platform checks booking state and cancellation policy.
3. Platform initiates payment reversal/void according to the payment service's capabilities and releases hotel and flight reservations.
4. Platform marks `CANCELLED` only when all mandatory cancellation operations succeed.

## 9. Non-functional requirements

- **Reliability:** timeouts on every remote call; bounded retry only for safe/idempotent operations.
- **Consistency:** no cross-service database transactions. Use a saga/orchestration workflow and compensating actions.
- **Security:** HTTPS outside local development; OIDC/JWT authentication; role- and relationship-aware authorization.
- **Performance:** establish measurable targets after baseline load testing. Initial target for local demo: p95 under 1 second for simple reads, excluding simulated provider delay.
- **Maintainability:** clear layers, DTO boundaries, no direct database access across services.
- **Observability:** structured logs, correlation/trace context, metrics and distributed traces.
- **Compatibility:** version APIs under `/api/v1`; document contracts in OpenAPI.
- **Accessibility/usability:** responsive layout, keyboard-accessible forms, clear validation and status feedback.

## 10. Acceptance criteria

- Search endpoints support valid filters and pagination.
- Invalid dates, missing fields and invalid traveler counts return `400` with field-level details.
- Missing/invalid token returns `401`; insufficient permission returns `403`.
- Unknown resource returns `404`; inventory conflict returns `409`.
- Booking success reserves flight, hotel and payment exactly once and returns `CONFIRMED`.
- Flight rejection causes no hotel/payment reservation.
- Hotel rejection releases a previously reserved flight.
- Payment rejection releases both flight and hotel.
- A timeout with an ambiguous outcome is not blindly retried unless idempotency is guaranteed; status is queried/reconciled.
- Repeating the same request with the same idempotency key returns the same booking/result.
- A different request reusing an already-consumed key is rejected with `409`.
- Cancellation cannot be performed twice with duplicate effects.
- WireMock tests prove provider behavior for success, rejection, slow response and unavailable provider.
- OpenAPI docs, integration tests, logs and traces are available to the reviewer.

## 11. Out of scope for initial release

- Real airline/hotel commercial integrations.
- Real payment gateway or card processing.
- Loyalty points, coupons, multi-currency exchange and tax engine.
- Multi-city itineraries and split hotel stays.
- Event-driven broker unless a later requirement justifies it.
- Production-scale deployment and high availability.

## 12. Risks and mitigations

| Risk | Mitigation |
|---|---|
| Partial booking when one service fails | Saga orchestration, compensation, reconciliation state |
| Duplicate payment on retry | Idempotency key and unique payment reference |
| Inventory race | Atomic conditional update / optimistic locking |
| Service unavailable | Timeout, circuit breaker, clear pending/failed state |
| Stale price/availability | Revalidate before reservation |
| Shared database coupling | Database/schema ownership per service |
| Scope drift | Keep three services and course-required hotel/flight simulators as explicit boundaries |

## 13. Open decisions

- Confirm cancellation windows and refund rules.
- Confirm whether the orchestration component is a separate deployable application or a module in a platform backend.
- Confirm exact repository entity names and existing endpoint contracts before implementation.
- Confirm currency and whether the demo uses one customer account per booking.


## 14. v1.1: not yet implemented
Keycloak/OIDC, service identities beyond a shared token, operator screens, optional extras, stored quotes, sorting options, ETag/If-Match, metrics and JSON logs, correlation ID fields, protection of the legacy CRUD endpoints, PostgreSQL and migrations.

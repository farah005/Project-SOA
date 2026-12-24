# TECHSTACK.md — Technology Stack
## Travel Reservation Platform

## 1. Stack principles

Use the professor's teaching environment as the baseline. Avoid adding technologies solely because they are popular. Keep the existing Java/Quarkus services and refactor incrementally.

## 2. Backend

| Area | Technology | Usage |
|---|---|---|
| Language | Java 21+ | All three domain services and orchestration backend |
| Framework | Quarkus 3.x | Runtime and dependency injection |
| REST API | Quarkus REST / Jakarta REST | HTTP resources |
| Interservice HTTP | Quarkus REST Client | Typed service-to-service clients |
| Validation | Jakarta Bean Validation / Hibernate Validator | Request and domain input validation |
| Persistence | Hibernate ORM with Panache | Persistence where already used |
| Database | H2 for tests/demo; PostgreSQL recommended for integrated persistent environment | Isolated persistence per service |
| API docs | SmallRye OpenAPI / Swagger UI | OpenAPI contract and interactive docs |
| Error format | RFC 9457 Problem Details | Consistent API errors |
| Resilience | SmallRye Fault Tolerance / MicroProfile Fault Tolerance | Timeout, retry, circuit breaker, bulkhead, fallback |
| Security | Quarkus OIDC + Keycloak | JWT validation and identity |
| Tests | JUnit 5, QuarkusTest, REST Assured | Unit and HTTP integration tests |
| Provider simulation | WireMock | Simulate provider outcomes and failures |
| Load testing | k6 | Load and latency testing |
| Observability | OpenTelemetry | Distributed traces and context propagation |
| Build | Maven + Maven Wrapper | Reproducible builds |

Pin exact Quarkus and extension versions through the Quarkus platform BOM. The course specifies Java 21+ and Quarkus 3.x; verify compatibility against the version already present in the repository before upgrading.

## 3. Frontend

The exact frontend framework should be selected based on the existing platform description/repository. Proposed default if no frontend exists:
- React + TypeScript.
- Vite for development/build.
- React Router for navigation.
- TanStack Query for API state and caching.
- React Hook Form + Zod for form handling/validation.
- Tailwind CSS for styling.
- Fetch or Axios for HTTP.
- OpenAPI-generated TypeScript client is optional once API contracts stabilize.

The browser talks only to the platform API, not directly to internal service ports.

## 4. Identity and security

- Keycloak for local identity provider.
- OIDC Authorization Code + PKCE for browser users.
- JWT bearer token validation by backend APIs.
- Roles: `CUSTOMER`, `OPERATOR`, `ADMIN`.
- Service identity for internal service calls.
- CORS allowlist.
- Secrets via environment variables locally and a secret manager in production.

## 5. Persistence and data ownership

Recommended integrated environment:
- PostgreSQL database per service, or separate database/schema with strict credentials and ownership.
- Flight service owns flight and seat reservation tables.
- Hotel service owns hotel, room and hotel reservation tables.
- Payment service owns account, ledger and payment tables.
- Booking orchestrator owns booking, saga-step and idempotency tables.

No cross-service foreign keys and no shared ORM entities. Each service uses its own migrations. H2 can remain useful for unit/integration tests, but an H2-only in-memory setup is not sufficient to demonstrate restart-safe saga behavior.

## 6. Local infrastructure

Docker Compose may run:
- frontend
- platform API / orchestrator
- vol-service
- hotel-service
- paiement-service
- PostgreSQL instances (or isolated databases)
- Keycloak
- optional OpenTelemetry Collector
- optional Jaeger/Tempo
- optional Prometheus/Grafana

Use health checks and explicit service dependencies. Configure ports through environment variables. Do not hardcode `localhost` in container-to-container URLs; use Compose service DNS names.

## 7. Course concepts mapped to implementation

| Course concept | Project implementation |
|---|---|
| REST resources and URI | `/api/v1/flights`, `/api/v1/hotels`, `/api/v1/bookings` |
| HTTP semantics | GET/POST/PUT/PATCH/DELETE with correct safe/idempotent behavior |
| JSON and MIME types | `application/json`, `application/problem+json` |
| DTO / Resource / Service / CDI | Separate transport, application and domain layers |
| Jakarta Bean Validation | Request DTO constraints and cross-field validation |
| OpenAPI | Document every public/internal API |
| REST Client | Typed clients from orchestrator to three services |
| Timeout | Explicit connection/read timeout |
| Retry | Bounded retry for transient and idempotent calls only |
| Circuit breaker | Stop repeated calls to failing dependency |
| Bulkhead | Limit concurrent calls to each dependency |
| Fallback | Return unavailable/pending, never fake success |
| Idempotency | Booking/payment/cancellation idempotency keys |
| OAuth 2.0 / OIDC / JWT | Keycloak authentication |
| RBAC | Customer/operator/admin role permissions |
| ABAC / ReBAC | Cancellation conditions and booking ownership |
| REST Assured | HTTP integration tests |
| WireMock | Simulated provider success/failure/latency |
| k6 | Search and booking load tests |
| Logs / metrics / traces | Structured logging and OpenTelemetry |
| OpenAPI contract | Swagger UI and contract review |

## 8. REST API conventions reference

Use https://restfulapi.net/ as a practical design reference, alongside the course's standards:
- RFC 9110 HTTP Semantics
- RFC 9457 Problem Details
- OpenAPI Specification
- RFC 7519 JWT
- OAuth 2.0 and OpenID Connect

REST is an architectural style, not a synonym for JSON over HTTP. Design around resources, representations and uniform HTTP semantics.

## 9. Development tools

- IntelliJ IDEA or VS Code.
- Git and GitHub.
- Postman or Bruno for manual API exploration.
- Docker Desktop.
- Maven.
- Swagger UI.
- Database client (DBeaver or equivalent).
- Browser developer tools.

## 10. Environment configuration

Example variable names (use local `.env.example` with placeholders only):
- `QUARKUS_HTTP_PORT`
- `QUARKUS_DATASOURCE_JDBC_URL`
- `QUARKUS_DATASOURCE_USERNAME`
- `QUARKUS_DATASOURCE_PASSWORD`
- `KEYCLOAK_URL`
- `KEYCLOAK_REALM`
- `FLIGHT_SERVICE_URL`
- `HOTEL_SERVICE_URL`
- `PAYMENT_SERVICE_URL`
- `OTEL_EXPORTER_OTLP_ENDPOINT`

Never commit real values. Use distinct configuration for dev, test and production.

## 11. Recommended implementation order

1. Audit repository and freeze current endpoint contract inventory.
2. Refactor domain layers and DTO validation service by service.
3. Standardize HTTP errors and OpenAPI.
4. Add persistence guarantees and inventory concurrency controls.
5. Implement orchestrator REST clients and booking saga.
6. Add idempotency and compensation/reconciliation.
7. Add WireMock and REST Assured tests.
8. Integrate Keycloak roles and ownership checks.
9. Add traces, metrics, structured logs and k6 baseline.
10. Build frontend screens and Docker Compose integration.

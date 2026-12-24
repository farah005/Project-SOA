# AGENT.md — Instructions for AI Coding Agents

## Mission

Implement and maintain the Travel Reservation Platform by refactoring the existing three-service Java/Quarkus project. Preserve useful existing functionality, improve boundaries and integrate the services through real booking business logic.

## Source of truth and required reading

Before editing code:
1. Read this file, `PRD.md`, `TDD.md`, `DESIGN.md` and `TECHSTACK.md`.
2. Inspect the repository README, `pom.xml` files, source packages, resources, entities, repositories, services, tests and configuration.
3. Treat the actual repository as the source of truth for existing class names, endpoint paths, entity fields and dependencies. Documentation examples are proposed contracts, not proof that those endpoints already exist.
4. Record mismatches between current implementation and documentation before making breaking changes.
5. Do not claim to have inspected files that are not available in the workspace.

## Architecture rules

- Maintain three independently deployable domain services: `vol-service`, `hotel-service`, `paiement-service`.
- Do not merge their databases, persistence entities or domain logic.
- Never let one service read or write another service's database.
- Use REST/JSON contracts for synchronous interservice communication.
- Keep orchestration separate from flight, hotel and payment domain invariants.
- If a separate orchestrator deployment would violate the assignment's service-count constraint, implement it as a clearly separated platform application/module and document the deployment choice.
- Do not add Kafka, a service mesh, GraphQL, gRPC or extra microservices unless an explicit requirement justifies the added complexity.

## Code organization

Prefer this flow:

`Resource (HTTP) -> Application Service -> Domain rules -> Repository`

- Resource classes handle HTTP mapping only.
- DTOs are API contracts; do not expose ORM entities directly.
- Validate incoming DTOs with Jakarta Bean Validation.
- Use constructor injection/CDI where appropriate.
- Keep transaction boundaries inside the service that owns the data.
- Use `BigDecimal` for monetary values.
- Use `UUID` or the existing established ID strategy consistently.
- Use enums for lifecycle states.
- Use clear names and small cohesive classes.

## API rules

- Base API path `/api/v1`.
- Use plural resource names and resource identifiers.
- Use HTTP methods according to semantics; do not create action-like endpoints unnecessarily.
- Return correct status codes (`201`, `202`, `204`, `400`, `401`, `403`, `404`, `409`, `502`, `503`, `504` as appropriate).
- Use `application/problem+json` for errors with stable machine-readable error codes.
- Add OpenAPI descriptions and examples.
- Use pagination for potentially large collections.
- Do not trust client-provided totals or authorization claims.
- Use `Idempotency-Key` for booking, payment and cancellation commands.
- Do not retry non-idempotent remote commands without an idempotency guarantee.

## Booking workflow rules

- Create a durable booking/saga record before remote side effects.
- Execute flight reservation, hotel reservation and payment in a documented order.
- Confirm only after every mandatory step succeeds.
- Compensate successful earlier steps when a later step fails.
- Record each step and compensation independently.
- Treat timeout as an unknown outcome, not automatically as failure.
- Query remote operation state by stable business reference before retrying an ambiguous command.
- Never silently swallow compensation failure; use `REQUIRES_RECONCILIATION`.
- Do not implement a fake refund if the payment service does not support it. Add a documented capability first.
- Ensure idempotent payment and reservation operations.

## Resilience

- Configure connect/read timeouts for every REST Client.
- Use bounded retry only for transient failures and safe/idempotent operations.
- Use circuit breaker and bulkhead where appropriate.
- Fallback must communicate unavailability; never invent successful availability, reservations or payments.
- Make resilience settings configurable by environment.
- Add WireMock tests for slow, failing and unavailable providers.

## Security

- Use Keycloak OIDC/JWT according to `TDD.md`.
- Validate issuer, audience, signature, expiry and required roles/scopes.
- Enforce customer ownership checks server-side.
- Separate customer, operator and administrator permissions.
- Protect internal service endpoints.
- Never place secrets in source control, frontend bundles, logs or examples.
- Do not log bearer tokens, passwords or sensitive account/payment data.
- Configure CORS with explicit allowed origins, not wildcard in production.

## Tests and quality gates

For every meaningful change:
1. Add/update unit tests for business rules.
2. Add REST tests for status, validation and error payload.
3. Add integration/contract tests for changed service contracts.
4. Add failure-path tests when changing orchestration or remote calls.
5. Run formatting, compilation and the relevant test suite.
6. Report exact commands and results. Never state tests passed if they were not run.

Required coverage areas:
- successful booking
- flight rejection
- hotel rejection and flight compensation
- payment rejection and hotel/flight compensation
- timeout with unknown remote outcome
- duplicate idempotency key, same payload
- duplicate key, different payload
- concurrent inventory reservation
- cancellation eligibility and compensation
- customer ownership and role authorization

## Dependency and version policy

- Java 21+.
- Quarkus 3.x, aligned with the course and mutually compatible extensions.
- Do not upgrade the Quarkus BOM or major dependencies casually.
- Keep Quarkus extensions compatible with the selected BOM.
- Use Maven wrapper if present.
- Prefer Quarkus REST, REST Client, Hibernate ORM with Panache (if already used), Hibernate Validator, SmallRye Fault Tolerance, OIDC and OpenAPI.
- Add dependencies only when used and explain why.

## Database rules

- Database ownership is per service.
- Use migrations for schema evolution (Flyway or Liquibase if selected).
- Preserve existing H2 support for tests if useful.
- Never use in-memory-only persistence for workflows that must survive restart.
- Add uniqueness constraints for booking references and idempotency keys.
- Use optimistic locking or atomic conditional updates for inventory.
- Avoid cross-service foreign keys.

## Frontend rules

- Keep the frontend as a client of the platform API; do not call internal microservices directly from the browser.
- Keep API base URLs in environment configuration.
- Handle loading, empty, validation, conflict, unavailable and pending states.
- Do not store long-lived secrets in browser storage.
- Render booking states with human-readable explanations.

## Git workflow

- Make small, focused changes.
- Do not delete existing code or rename public endpoints without checking callers and documenting migration.
- Avoid unrelated formatting churn.
- Do not commit `.env`, secrets, local databases, build outputs or IDE-specific files.
- Update docs and OpenAPI whenever a contract changes.
- Summarize changed files, design decisions, tests run and known limitations in every implementation report.

## Definition of done

A feature is done only when:
- behavior matches the PRD;
- service ownership boundaries are respected;
- validation and authorization are implemented;
- errors and HTTP semantics are correct;
- relevant tests pass;
- OpenAPI and docs are updated;
- logs/traces are sufficient to diagnose failures;
- no secrets or sensitive data are exposed.

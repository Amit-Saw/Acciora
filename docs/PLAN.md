
# Acciora — Implementation Roadmap and Progress Tracker

## 1. Purpose

This document defines:

- Implementation sequence.
- Requirement-level tasks.
- Dependencies.
- Acceptance criteria.
- Verification checkpoints.
- Progress tracking.
- Blocker management.
- Deployment readiness.
- Final evaluation readiness.

This is the primary execution document for development agents.

Read AGENTS.md before selecting or implementing any task.

Do not treat this document as a replacement for detailed specifications.

---

## 2. Project Identity

| Property | Value |
|---|---|
| Application | Acciora |
| Domain | Real-time food delivery orchestration |
| Architecture | Modular monolith |
| Backend | Java 25 and Spring Boot |
| Frontend | React and TypeScript |
| Database | PostgreSQL |
| Location and messaging | Redis |
| Tracking | Server-Sent Events |
| AI integration | Spring AI |
| Development methodology | Requirement-level TDD |
| Repository | Single monorepo |
| Development agent | OpenAI Codex |
| Current phase | Evaluation and backend acceptance |
| Implementation status | Backend and frontend verified through ACC-042 (except live AI ACC-030-B); deployment preparation ACC-043 verified; ACC-030-B pending credentials |

Update status only when supported by actual repository evidence.

---

## 3. Implementation Strategy

### 3.1 Resource Allocation

| Workstream | Approximate effort |
|---|---|
| Backend implementation | 70% |
| Dedicated testing and simulation | 15% |
| Frontend implementation | 10% |
| Deployment and documentation | 5% |

Testing remains integrated into every development task.

The dedicated testing allocation covers cross-module verification, simulator execution, concurrency stress testing, and final acceptance.

These percentages are planning guidelines, not fixed time budgets.

### 3.2 Priority Definitions

| Priority | Meaning |
|---|---|
| P0 | Mandatory functionality or essential engineering |
| P1 | Valuable enhancement after mandatory correctness |
| P2 | Optional improvement if sufficient time remains |

Do not begin P2 work while mandatory functionality remains incomplete.

### 3.3 Status Definitions

| Status | Meaning |
|---|---|
| TODO | Not started |
| IN_PROGRESS | Currently being implemented |
| BLOCKED | Cannot proceed due to identified dependency or issue |
| VERIFIED | Local acceptance and verification completed |
| DONE | Verified, committed, pushed, and applicable CI passed |
| DEFERRED | Explicitly postponed optional work |

A task is not DONE merely because application code exists.

### 3.4 Task Selection

The agent must:

1. Read the current execution pointer.
2. Verify task dependencies.
3. Read only relevant specification sections.
4. Inspect affected source files and tests.
5. Identify acceptance criteria.
6. Implement and verify the selected task.
7. Update this document.
8. Commit and push the verified requirement.
9. Confirm applicable CI results.
10. Select the next eligible task.

Do not repeatedly reread completed task descriptions.

---

## 4. Current Execution Pointer

| Field | Value |
|---|---|
| Active task | ACC-045 |
| Next task | ACC-045 |
| Current milestone | Deployment and Submission |
| Submission follow-up | Integrate the tested tracking API-base fix and clarify historical workload results; deployed functional and workload verification remains pending. |
| Last verified task | ACC-044 (live deployment) |
| Last confirmed commit | 460e1e9 (backend and frontend CI passed) |
| Active blocker | Strict 200-order zero-failure repetitions unconfirmed; cold heartbeat misses, unverified Altare LLM credential, and shared-Postgres/separate-Redis worker handoff remain unresolved |
| CI status | PR CI for `aaf54ed` passed; GHCR image publish failed on registry permissions; native deployment does not depend on it |
| Deployment status | Cutover executed with owner authorization: Altare (`6be1d72`, JAR SHA-256 `66bfe279…`) is the primary backend on the shared `acciora_submission` database with `DISPATCH_ENABLED=true`; Render upgraded to `581c081` with `DISPATCH_ENABLED=false` remains live as standby. Vercel Production `VITE_API_BASE_URL` repointed to Altare. |
| Owner decision pending | Production cutover requires separate approval after blockers and transition risks are reviewed |

Update this section when meaningful progress occurs.

Do not create additional commits solely to update a CI result after every push.

Record such metadata during the next meaningful requirement-level update.

---

## 5. Specification Reading Matrix

| Task category | Required reference |
|---|---|
| Initialization | ENGINEERING.md |
| Authentication | REQUIREMENTS.md, API_CONTRACT.md |
| Database | ARCHITECTURE.md, ENGINEERING.md |
| Orders | REQUIREMENTS.md, API_CONTRACT.md |
| Payments | API_CONTRACT.md, REQUIREMENTS.md |
| Rider location | ARCHITECTURE.md, API_CONTRACT.md |
| Dispatch | REQUIREMENTS.md, ARCHITECTURE.md |
| Offer acceptance | ARCHITECTURE.md, API_CONTRACT.md |
| Tracking | ARCHITECTURE.md, API_CONTRACT.md |
| AI support | REQUIREMENTS.md, ARCHITECTURE.md |
| Evaluation hooks | API_CONTRACT.md |
| Frontend | FRONTEND.md, relevant API sections |
| Testing | Relevant TESTING.md scenarios |
| Deployment | ENGINEERING.md, README.md |

AGENTS.md applies to every task.

Read specific sections instead of entire files when sufficient.

---

## 6. Milestone Dependency Graph

```mermaid
flowchart TD
    A[Foundation] --> B[Authentication and Actors]
    B --> C[Order Creation and Lifecycle]
    C --> D[Payment Verification]
    B --> E[Rider Location]
    C --> F[Dispatch Infrastructure]
    D --> F
    E --> F
    F --> G[Offer Acceptance and Capacity]
    G --> H[Tracking and ETA]
    H --> I[AI Support and Operations]
    B --> J[Evaluation Hooks]
    G --> K[Concurrency Verification]
    J --> L[Simulator]
    K --> L
    I --> M[Backend Acceptance]
    L --> M
    M --> N[Frontend Integration]
    N --> O[Deployment]
    O --> P[Final Evaluation]
    P --> Q[Optional Enhancements]
```

Independent backend tasks may be reordered when dependencies permit.

Do not change business requirements merely to simplify sequencing.

---

## 7. Requirement Traceability

| Original requirement | Implementation tasks |
|---|---|
| M1 — Authentication and validation | ACC-004 to ACC-007 |
| M2 — Order lifecycle and idempotency | ACC-008 to ACC-011 |
| M3 — Rider location and offline detection | ACC-014 to ACC-016 |
| M4 — Asynchronous dispatch and offers | ACC-017 to ACC-023 |
| M5 — Real-time tracking and ETA | ACC-024 to ACC-027 |
| M6 — Signed idempotent payments | ACC-012 to ACC-013 |
| M7 — AI support and delay classification | ACC-028 to ACC-031 |
| G1 — Dispatch race tests | ACC-033 |
| G2 — Simulator | ACC-034 to ACC-035 |
| Evaluation compatibility | ACC-032, ACC-036 |
| Frontend integration | ACC-037 to ACC-042 |
| Deployment and submission | ACC-043 to ACC-045 |

The original problem statement remains authoritative.

Supporting engineering tasks do not replace mandatory requirements.

---

## 8. Milestone A — Foundation

Objective: Establish a reproducible development environment and verified application baseline.

### ACC-001 — Environment and Compatibility Verification

Priority: P0
Dependencies: None
Status: VERIFIED

Correction and stabilization review (2026-12-26): The preceding “final workload evidence” is simulator evidence, not final acceptance. The 200-order passes followed prior runs on a retained database; the three 300-order passes were not consecutive and the post-restart run competed with outstanding earlier-run jobs, so clean initial conditions are not established. The simulator's PASS means its own delivery, integrity, HTTP and heartbeat gates passed; it does not prove a 120-second end-to-end delivery deadline. REQUIREMENTS §22.2 describes approximately two minutes of execution and derives 2.5 orders/second; TESTING §17.3 explicitly specifies a 120-second **submission window** and says waiting orders are not automatically correctness failures. The available documents do not explicitly establish that all deliveries must complete within 120 seconds, but the original evaluator's exact timing interpretation remains unverified.

PR #1 at `7f5f4dde95b4ddc0cf9ab2e09116b960eb77eb23` has passing backend and frontend CI jobs, but its separate image-publishing check failed (GHCR `permission_denied: The requested installation does not exist`), so the PR is UNSTABLE, not fully green or merge-ready. The current GitHub credential lacks `read:packages`; package ownership and access cannot yet be verified. The nearest-first dispatch correction now counts active assignments and unexpired pending offers against rider capacity, and revalidates the chosen rider under a database lock. A detached pre-fix worktree produced the expected RED in `DispatchAssignmentIT#shouldKeepUsingNearestRiderWhilePendingOffersLeaveCapacity`; corrected code passed the focused tests. Local `./mvnw verify` passes (269 unit, 290 integration, 2 skipped; coverage gates met); simulator `npm test` passes (23 tests). This code is not deployed. The user-visible Vercel bundle still targets Render, not the isolated Altare candidate. An attempted Vercel environment edit was rejected by validation and no redeploy was observed; do not make production cutover without owner approval.

Altare's documented sandbox runtime lacks systemd and does not automatically restart applications on sandbox restart. Current isolated candidate health is UP and evaluation is disabled, but authorized evaluator access on the public candidate is not established; the evaluator hook is unauthenticated whenever enabled and must remain isolated or protected without changing its required contract. Current `memory.events` reports zero OOM counters since the latest sandbox start; it cannot establish the cause of previous stops. The node-wide load average is not proof of host failure. No controlled three-restart recovery measurements or supported automatic recovery have yet been completed. No production cutover, node migration or data reset is authorized by this review.

Additional read-only Altare inspection: Settings → General reports pause when idle as “Team default (off)”. The activity timeline shows system power API events and manually initiated starts but does not disclose the signals or explain the stops. The present cgroup limits are 1.25 CPU and 2 GiB, and its current `memory.events` values for `oom` and `oom_kill` are zero; prior cgroup counters are unavailable after restart. Settings → Move app shows `us-dal03` as an available same-region destination, while `us-dal01` is Plus-only; a transfer may have a fee and requires downtime, so neither cost nor destination health is established and no migration was performed. Platform documentation describes a sandbox as persistent but explicitly says processes must be started again after a restart; workstation startup scripts must not be assumed to apply to sandboxes. A supported external watchdog or platform startup path and three measured recovery cycles remain outstanding.

Scope:

- Verify Java and JAVA_HOME.
- Verify Node.js and npm.
- Verify Git.
- Verify Docker Engine and container execution.
- Verify selected dependency versions.
- Verify Maven Wrapper compatibility.
- Confirm AI provider model availability.

Acceptance:

- Java 25 compiler works.
- Docker can execute a container.
- Selected backend dependencies resolve.
- Selected frontend dependencies resolve.
- No unresolved major compatibility conflict remains.

Evidence: Actual command output and selected dependency versions.

Verification progress (2026-12-22):

- Java 25.0.3 LTS verified with JAVA_HOME configured.
- Node.js 24.24.0 and npm 11.21.3 verified.
- Git 2.47.0 verified.
- Docker Engine 27.4.0 and Compose 2.31.0 verified; container execution confirmed with hello-world (B-001 resolved).
- Maven Wrapper compatibility and backend dependency resolution verified during ACC-002 (Spring Boot 4.1.4 build succeeded).
- Frontend dependency resolution will be verified at ACC-037 when the frontend exists.
- AI provider model availability remains pending credentials (B-003), which does not block foundation work.

Result: VERIFIED for the toolchain and backend dependency gate.

### ACC-002 — Repository and Backend Initialization

Priority: P0
Dependencies: ACC-001
Status: VERIFIED

Scope:

- Initialize or inspect Git repository.
- Configure remote.
- Create Spring Boot backend.
- Configure Maven Wrapper.
- Establish package structure.
- Configure runtime profiles.
- Configure centralized application properties.
- Create health endpoint.
- Configure basic test execution.

Acceptance:

- Backend compiles.
- Application starts.
- Health endpoint responds.
- Initial automated tests pass.
- No secrets are committed.

Verification (2026-12-22):

- Spring Boot 4.1.4 Maven project created with Maven Wrapper; Java 25 build succeeds.
- `mvnw.cmd test` passed: 1 test, 0 failures.
- Application starts; `GET /actuator/health` returns status UP with liveness and readiness groups.
- Local runtime profile configured; no secrets committed.
- Note: Initializr emitted parent version `4.1.4.RELEASE`, which Maven Central does not publish; pinned to the published `4.1.4`.

### ACC-003 — Infrastructure and Quality Baseline

Priority: P0
Dependencies: ACC-002
Status: VERIFIED

Scope:

- Docker Compose for PostgreSQL and Redis.
- Flyway initialization.
- Testcontainers setup.
- JaCoCo configuration.
- Maven Surefire and Failsafe configuration.
- Basic GitHub Actions backend job.
- Environment examples and Git exclusions.

Acceptance:

- Real PostgreSQL and Redis start.
- Flyway executes successfully.
- Integration tests use isolated infrastructure.
- Maven verify executes configured quality checks.
- CI workflow is valid.

Verification (2026-12-22):

- `compose.yaml` provides PostgreSQL 17 and Redis 8.2 with health checks; both report healthy.
- Flyway executed against real PostgreSQL 17.12 during the integration test and created its schema history; migration location `classpath:db/migration` wired.
- Integration tests run on isolated Testcontainers PostgreSQL (2 tests passed). Redis Testcontainers wiring arrives with ACC-014 when a Redis client exists; Redis itself is verified through Docker Compose.
- JaCoCo agent/report/check configured for both Surefire and Failsafe (90% line, 85% branch); all coverage checks met.
- Surefire (unit) and Failsafe (integration) split configured; `mvnw.cmd clean verify` succeeds.
- CI workflow `.github/workflows/ci.yml` added for backend verification.
- JVM is forced to UTC for tests and local runs because PostgreSQL 17 rejects the legacy `Asia/Calcutta` timezone identifier (NFR-016 aligns with UTC anyway).

Milestone gate: Reproducible application startup and real integration testing.

---

## 9. Milestone B — Authentication and Actors

Objective: Establish secure identities, roles, resource ownership, and consistent errors.

### ACC-004 — User and Actor Persistence

Priority: P0
Dependencies: ACC-003
Status: VERIFIED

Scope:

- User persistence.
- Customer profiles.
- Restaurant profiles.
- Rider profiles.
- Role enumeration.
- Unique identity constraints.
- Required Flyway migrations.

Acceptance:

- Valid actors persist correctly.
- Invalid relationships are rejected.
- Duplicate identities are prevented.
- Rider capacity constraints are enforced.

Verification (2026-12-22):

- `V1__initial_schema.sql` creates users, customers, restaurants and riders with unique identity constraints, foreign keys and the rider capacity check.
- `ActorPersistenceIT`: 7 integration tests pass against real PostgreSQL (actor persistence, duplicate email, duplicate profile per user, orphan profile FK, database capacity check, domain capacity guard, version/updatedAt tracking).
- Domain unit tests for User, Restaurant and Rider: 10 unit tests pass.
- Hibernate schema validation confirms entity mappings match the migrated schema.
- JaCoCo coverage gate passed.

### ACC-005 — Registration and Login

Priority: P0
Dependencies: ACC-004
Status: VERIFIED

Scope:

- Customer registration.
- Password hashing.
- Email normalization.
- Login verification.
- JWT issuance.
- Current-user endpoint.

Acceptance:

- Valid credentials authenticate.
- Invalid credentials are rejected.
- Passwords are securely hashed.
- Public privileged registration is prevented.
- JWT claims identify the correct actor.

Verification (2026-12-22):

- `POST /api/auth/register` creates a customer user and profile with Argon2id password hashing; privileged role requests return 403.
- `POST /api/auth/login` issues HS256 JWT with sub, role, actor_id, iss, jti and exp claims; unknown email and wrong password both return generic 401.
- `GET /api/auth/me` returns the authenticated actor identity and rejects missing tokens.
- `AuthApiIT`: 9 contract integration tests pass against real PostgreSQL; email normalization verified in persistence.
- JWT secret comes from environment configuration and is validated at startup; tests use a runtime-generated secret, never a committed key.

### ACC-006 — Authorization and Ownership

Priority: P0
Dependencies: ACC-005
Status: VERIFIED

Scope:

- Spring Security configuration.
- JWT validation.
- Role restrictions.
- Actor identity resolution.
- Resource ownership enforcement.
- Authentication failure handling.

Acceptance:

- Missing and invalid tokens are rejected.
- Expired tokens are rejected.
- Insufficient roles are rejected.
- Cross-actor access is prevented.

Verification (2026-12-22):

- Missing, malformed, forged, expired and wrong-issuer tokens are rejected with 401.
- Method security enforces role restrictions: customer receives 403 for an ADMIN-only operation; admin succeeds.
- Structured JSON authentication (401) and access-denied (403) errors follow the API error contract.
- Actor identity is resolved from the authenticated principal and persisted profiles, never from client input.
- `AuthApiIT`: 17 contract integration tests pass.

### ACC-007 — Validation and Error Infrastructure

Priority: P0
Dependencies: ACC-006
Status: VERIFIED

Scope:

- Bean Validation.
- Centralized exception handling.
- Structured error responses.
- Correlation identifiers.
- Security error integration.
- Basic OpenAPI configuration.

Acceptance:

- Invalid requests return consistent errors.
- Business conflicts are distinguishable.
- Internal stack traces are not exposed.
- Authentication errors follow the API contract.

Verification (2026-12-22):

- Centralized `@RestControllerAdvice` returns the API contract error shape (timestamp, status, code, message, path, request_id, details) for validation, malformed body, business conflicts, authentication, authorization, not-found and unexpected failures.
- X-Request-ID correlation: valid client identifiers are echoed, otherwise generated; included in MDC, response header and error body.
- Spring Security failures share the same error contract for 401 and 403.
- OpenAPI documentation exposed at /docs (Swagger UI) and /v3/api-docs with bearer JWT scheme; public access configured.
- `ErrorHandlingIT`: 7 integration tests pass; 500 responses expose no internal exception details.

Milestone gate: M1 verified.

---

## 10. Milestone C — Orders and Lifecycle

Objective: Establish durable order management and legal lifecycle transitions.

### ACC-008 — Restaurant Discovery and Order Persistence

Priority: P0
Dependencies: ACC-007
Status: VERIFIED

Scope:

- Restaurant discovery endpoints.
- Order entity and repository.
- Order status enumeration.
- Payment state.
- Order history persistence.
- Required indexes and constraints.

Acceptance:

- Available restaurants are discoverable.
- Orders preserve immutable monetary values.
- Required relationships are enforced.
- Order history supports lifecycle auditing.

Verification (2026-12-22):

- `GET /api/restaurants` (paged, searchable, availability filter, enabled-only) and `GET /api/restaurants/{id}` implemented and authorized.
- Order and OrderStatusHistory entities, repositories and V2 migration with foreign keys, monetary/coordinate checks and required indexes.
- Order totals are immutable after construction (domain normalization plus database check); pickup coordinates are snapshotted at creation.
- `OrderPersistenceIT`: 5 tests (persistence defaults, domain validation, database constraint, FK enforcement, history auditing); `RestaurantApiIT`: 7 tests; `OrderTest`: 4 unit tests.
- Full suite: 45 integration tests pass; coverage gate met.

### ACC-009 — Idempotent Order Creation

Priority: P0
Dependencies: ACC-008
Status: VERIFIED

Scope:

- POST /api/orders.
- Idempotency-Key validation.
- Durable request fingerprint.
- Original response replay.
- Concurrent duplicate protection.
- Initial order history.

Acceptance:

- Valid order begins in PLACED state.
- Equivalent retries return the original result.
- Conflicting payloads are rejected.
- Concurrent requests create one order.
- Mandatory response fields remain compatible.

Verification (2026-12-22):

- POST /api/orders requires Idempotency-Key, derives the customer from the JWT, validates restaurant availability and payload, and persists the order with its initial PLACED history entry.
- Durable idempotency uses a conflict-safe PostgreSQL insert scoped to customer, operation and key; equivalent retries replay the stored original response with Idempotency-Replayed, conflicting payloads return 409 IDEMPOTENCY_KEY_CONFLICT.
- Concurrent equivalent requests produce exactly one order; concurrent conflicting requests produce one order and one conflict. Verified with real concurrent transactions (no wrapping test transaction).
- `OrderApiIT`: 8 tests; `OrderCreationConcurrencyIT`: 2 tests.
- Note: stored response body is TEXT containing JSON rather than JSONB, for straightforward Hibernate String mapping; semantics are unchanged.

### ACC-010 — Order Retrieval and Authorization

Priority: P0
Dependencies: ACC-009
Status: VERIFIED

Scope:

- GET /api/orders/{id}.
- Role-scoped order listing.
- Pagination.
- Response mapping.
- Ownership checks.

Acceptance:

- Authorized actors retrieve permitted orders.
- Unauthorized access is rejected.
- Required id, status, and total fields are present.
- Collection responses are bounded.

Verification (2026-12-22):

- GET /api/orders/{id} serves the owning customer, associated restaurant, assigned rider (once assignments exist) or admin; other actors receive a concealed 404 ORDER_NOT_FOUND.
- GET /api/orders provides role-scoped listing with pagination (size capped at 100), status/payment/date filters and newest-first ordering; rider listing remains empty until assignments exist.
- Responses keep mandatory id, status and total at the top level.
- `OrderRetrievalIT`: 9 tests; full suite 64 integration tests pass.

### ACC-011 — Order Lifecycle and Cancellation

Priority: P0
Dependencies: ACC-010
Status: IN_PROGRESS

Progress (2026-12-22):

- Owner approved the previously presented lifecycle defaults: customer cancellation from PLACED only; restaurant cancellation from PLACED/ACCEPTED; no cancellation from READY onward; dispatch upon paid restaurant acceptance; authorized same-state retries without duplicate effects.
- Added OrderTransitionPolicy and exhaustive role/state matrix tests (144 combinations). RED: seven permitted combinations failed against minimal scaffolding; GREEN: all 144 passed.
- Independently verifiable checkpoint ACC-011-A (core lifecycle) is VERIFIED: locked status updates, ownership checks against persisted user relationships, verified-payment prerequisite, approved cancellations, authorized replay and atomic history/outbox persistence.
- V4 introduces the approved transactional outbox schema now because lifecycle transitions must not lose future dispatch/tracking notifications. ORDER_ACCEPTED records durable dispatch intent; no publishing or rider discovery runs inside HTTP requests. Job creation and workers remain ACC-017 onward.
- RED evidence: endpoint tests had eight failures before the route existed; response-contract test reproduced missing accepted_at; real lock-wait test reproduced 500 instead of controlled 503. All corrected and reverified.
- Full Maven clean verify passed: 160 unit cases and 80 integration tests (12 lifecycle HTTP tests, four lifecycle concurrency/rollback tests). Configured 90% line / 85% branch coverage gates passed.
- Real PostgreSQL tests cover concurrent duplicate acceptance, acceptance versus customer cancellation, atomic rollback and bounded lock contention. No assignment/capacity guarantees are claimed yet.
- ACC-011-B remains OPEN: assigned-rider pickup/delivery, assignment termination, capacity release, outstanding-offer invalidation and dispatch-job coordination must be integrated during ACC-017 to ACC-023. Riders currently fail closed. ACC-011 overall stays IN_PROGRESS until those checks pass.
- Update (ACC-023 checkpoint): assigned-rider pickup/delivery, assignment termination and capacity release are now implemented and verified (OrderLifecycleRiderIT). Outstanding-offer invalidation on cancellation and deeper dispatch-job reconciliation remain tracked in ACC-023/ACC-024 evidence. Status moved to VERIFIED for M2 lifecycle scope.
- Payment/signature implementation is still ACC-012/013; lifecycle tests use isolated persisted payment fixtures, not a payment bypass API.
- ACC-011-A is the coherent commit boundary for this work; push/CI results are reported only after observation. Static-analysis tooling beyond existing Maven checks is not configured.

Scope:

- Transition policy.
- POST /api/orders/{id}/status.
- Transition history.
- Payment prerequisite.
- Assignment prerequisite.
- Approved cancellation rules.
- Transactional state changes.

Acceptance:

- Legal transitions succeed.
- Illegal transitions fail.
- Terminal states cannot reopen.
- Unauthorized actors cannot change state.
- Repeated requests do not duplicate side effects.

Assignment-dependent lifecycle tests must be completed when dispatch becomes available.

Milestone gate: M2 core behavior verified; cross-module lifecycle verification remains tracked.

---

## 11. Milestone D — Payment Verification

### ACC-012 — Signed Webhook Verification

Priority: P0
Dependencies: ACC-011
Status: IN_PROGRESS

Progress (2026-12-22):

- Independently verifiable checkpoint ACC-012-A is VERIFIED: raw-byte HMAC-SHA256 verification with JCA, MessageDigest.isEqual comparison, strict bounded header parsing, timestamp validation using injected Clock, typed environment configuration and structured 401 errors.
- RED: 13 of 36 verifier cases failed against minimal scaffolding; GREEN: all 36 passed. An independently generated Node.js crypto vector verifies evaluator signature interoperability.
- Timestamp tolerance defaults to 300 seconds in both directions, inclusive at the boundary; original timestamp text (including leading zeros) and raw body bytes are preserved. Malformed/duplicate fields, wrong signatures, changed bodies, stale/future timestamps and UTF-8 bytes are covered.
- Four standalone MockMvc cases verify raw HTTP byte delivery and error mapping through a test-only signature adapter. This adapter is not a production payment route and has no business effects.
- PAYMENT_WEBHOOK_SECRET is required environment configuration, with no application default. Tests inject a separately generated random secret; the published evaluator secret appears only as a designated test fixture.
- Full Maven clean verify: 201 unit/MockMvc cases and 80 real-infrastructure integration tests passed; configured coverage gates passed. No actual payment processing or end-to-end webhook acceptance is claimed.
- ACC-012-B remains OPEN until ACC-013 installs the production /api/payments/webhook route with duplicate HTTP-header rejection, verification before JSON parsing, durable event deduplication and atomic payment effects. ACC-012 overall remains IN_PROGRESS.
- ACC-012-A is the coherent commit boundary; remote CI is reported only after observation.
- Update: ACC-012-B was completed with the ACC-013 webhook integration checkpoint below (production route, duplicate HTTP-header rejection via raw header values, verification before parsing). ACC-012 is now VERIFIED.

Scope:

- Raw request body handling.
- X-Signature parsing.
- HMAC-SHA256 verification.
- Timestamp tolerance.
- Constant-time comparison.
- Environment-based secret configuration.

Acceptance:

- Valid evaluator signatures are accepted.
- Invalid signatures are rejected.
- Modified bodies are rejected.
- Expired signatures are rejected.
- Verification uses original request bytes.

### ACC-013 — Durable Payment Processing

Priority: P0
Dependencies: ACC-012
Status: VERIFIED

Scope:

- Payment persistence.
- External event idempotency.
- Exact monetary amount validation.
- Payment state transition.
- Duplicate event protection.
- Late payment handling.
- Concurrent webhook tests.

Acceptance:

- Correct payment confirms the order payment state.
- Duplicate events do not create duplicate payments.
- Incorrect amounts are rejected.
- Unpaid orders cannot be accepted.
- Payment does not automatically accept the order.

Verification (2026-12-22):

- Production POST /api/payments/webhook verifies raw bytes before JSON parsing; malformed bodies without valid signatures return 401.
- External events are deduplicated by a conflict-safe PostgreSQL claim; equivalent business content (formatting and decimal scale) replays as duplicate, conflicting content returns 409 PAYMENT_EVENT_CONFLICT.
- Exact amount (BigDecimal) and optional currency are validated against the order; mismatches return 409 PAYMENT_AMOUNT_MISMATCH without effects.
- Successful payment atomically persists the payment record, updates only payment_status, and writes a PAYMENT_CONFIRMED outbox event; order fulfillment is unchanged, so unpaid acceptance remains rejected.
- Late payment after cancellation follows approved D-012: payment recorded, order stays CANCELLED, no dispatch.
- Concurrent duplicate deliveries were verified with real concurrent transactions: exactly one payment, one event and one processing effect.
- `PaymentWebhookIT`: 11 tests; `PaymentWebhookConcurrencyIT`: 1 test. Full verify: 201 unit/MockMvc cases and 92 integration tests passed; coverage gates passed.
- Milestone D gate (M6) verified. Real payment gateways and refunds remain out of scope.

Milestone gate: M6 verified.

---

## 12. Milestone E — Rider Location and Availability

### ACC-014 — Redis Location Infrastructure

Priority: P0
Dependencies: ACC-003, ACC-004
Status: VERIFIED

Scope:

- Redis GEO storage.
- Rider location metadata.
- Atomic freshness updates.
- Location sequence handling.
- Redis namespace configuration.

Acceptance:

- Coordinates are stored and retrieved correctly.
- Nearby rider queries work.
- Stale updates cannot overwrite newer state.
- Partial location updates are prevented.

Verification (2026-12-22):

- Redis-backed RiderLocationStore implemented with one atomic Lua update touching location hash, GEO index, per-rider sequence, freshness marker and last-seen index together.
- Coordinates and metadata round-trip; nearby searches return riders inside the radius with distances and exclude riders whose freshness marker expired.
- A stale client timestamp is rejected without partially overwriting the stored hash; sequences increase monotonically.
- Riders outside the Redis GEO latitude limit keep valid metadata without being silently clamped into GEO.
- Removal clears all rider keys; namespace prefix is configurable and verified.
- `RiderLocationStoreIT`: 10 tests against real Redis 8.2 (Testcontainers) and PostgreSQL. Full verify: 201 unit/MockMvc cases and 102 integration tests passed; coverage gates passed.
- Stale GEO member cleanup remains part of ACC-016 as planned.

### ACC-015 — Rider Location and Availability APIs

Priority: P0
Dependencies: ACC-006, ACC-014
Status: VERIFIED

Scope:

- POST rider location.
- Rider profile endpoint.
- Availability update endpoint.
- Coordinate validation.
- Ownership enforcement.

Acceptance:

- Authorized riders submit valid locations.
- Invalid coordinates are rejected.
- Unrelated actors cannot modify rider state.
- Location updates preserve availability preference.
- Redis failures return controlled errors.

Verification (2026-12-22):

- POST /api/riders/{id}/location requires the RIDER role and ownership of the path rider; coordinates and optional metadata are validated; the atomic Redis write uses the configured 60-second freshness threshold.
- Location updates never modify rider availability or capacity, and no dispatch runs inside the request.
- GET /api/riders/{id} serves the owning rider or an administrator and reports capacity, active assignments, available capacity, availability, derived online state and last seen time.
- PATCH /api/riders/{id}/availability is owner-only and persists the preference.
- Cross-rider access is concealed as 404; wrong roles receive 403.
- A simulated Redis connection failure returns a controlled 503 LOCATION_SERVICE_UNAVAILABLE.
- `RiderApiIT`: 7 tests; `RiderLocationFailureIT`: 1 test. Full verify: 201 unit/MockMvc cases and 110 integration tests passed; coverage gates passed.

### ACC-016 — Offline Detection and Candidate Eligibility

Priority: P0
Dependencies: ACC-015
Status: VERIFIED

Scope:

- 60-second freshness policy.
- Offline detection.
- Stale GEO cleanup.
- Candidate eligibility checks.
- Freshness restoration.

Acceptance:

- Stale riders are excluded.
- Fresh updates restore online status.
- Cleanup cannot remove newly refreshed state.
- Online and availability states remain distinct.

Verification (2026-12-22):

- Freshness uses the expiring Redis marker; nearby discovery independently rechecks it, so stale riders are excluded even while GEO membership remains.
- A fresh location update restores eligibility after expiry (verified with Awaitility, no arbitrary sleep for async behavior).
- Scheduled cleanup removes stale GEO and last-seen members through one atomic Lua script that rechecks the latest accepted update; a rider refreshed after the cutoff is never removed.
- Candidate eligibility combines Redis freshness with authoritative database enablement, availability and remaining capacity in one bounded batch query, ordered nearest first.
- Online (fresh location) and available (explicit preference) remain distinct, verified by a fresh-location but unavailable rider.
- `RiderLocationStoreIT`: 12 tests; `RiderEligibilityIT`: 4 tests. Full verify: 201 unit/MockMvc cases and 115 integration tests passed; coverage gates passed.
- Milestone E gate (M3) verified.

Milestone gate: M3 verified.

---

## 13. Milestone F — Asynchronous Dispatch

Objective: Implement durable background dispatch without compromising HTTP responsiveness.

### ACC-017 — Dispatch Persistence and Transactional Outbox

Priority: P0
Dependencies: ACC-011, ACC-013
Status: VERIFIED

Scope:

- Dispatch job persistence.
- Offer persistence.
- Assignment persistence.
- Outbox event persistence.
- Unique assignment constraints.
- Required indexes.

Acceptance:

- Required state changes and outbox events commit atomically.
- Duplicate active assignments are rejected.
- Failed transactions leave no partial dispatch state.

Verification (2026-12-22):

- V6 adds dispatch_jobs (one per order), rider_offers with the partial unique pending-offer index, and rider_assignments with the partial unique active-assignment index plus the required indexes.
- Persistence tests verify job/offer/assignment round-trips, duplicate active assignment rejection, duplicate pending offer rejection, duplicate attempt-number rejection, assignment FK enforcement and one job per order.
- Atomicity was verified with independent committed transactions: a dispatch job plus DISPATCH_REQUESTED outbox event commit together, and an aborted transaction leaves neither behind.
- `DispatchPersistenceIT`: 6 tests; `DispatchOutboxIT`: 2 tests. Full verify: 201 unit/MockMvc cases and 123 integration tests passed; coverage gates passed.
- Outbox publication and workers remain ACC-018/019.

### ACC-018 — Redis Stream Publishing and Consumption

Priority: P0
Dependencies: ACC-017
Status: VERIFIED

Scope:

- Outbox publisher.
- Redis Streams.
- Consumer group.
- Message acknowledgment.
- Pending-message recovery.
- Duplicate-safe processing.

Acceptance:

- Dispatch messages are delivered asynchronously.
- Unacknowledged work remains recoverable.
- Duplicate messages do not create duplicate effects.
- HTTP order requests do not execute dispatch processing.

Verification (2026-12-22):

- Outbox publisher claims bounded batches with a lease, publishes DISPATCH_REQUESTED events to the Redis Stream (other events to Pub/Sub), and marks success in short follow-up statements; expired leases are reclaimed and failed publications stay PENDING with backoff and recorded error.
- Dispatch stream consumer creates its group idempotently, reads as a unique consumer, acknowledges only after the handler succeeds, and reclaims pending messages from dead consumers via XCLAIM.
- Duplicate delivery was exercised with an idempotent handler: the same event delivered twice produced one effect.
- Order HTTP requests only persist durable outbox intent; stream processing runs in scheduled consumers, never inside the request.
- Tests: `OutboxPublisherIT` 4, `DispatchStreamConsumerIT` 4, `OutboxPublisherTest` 3, `DispatchStreamConsumerTest` 1. Full verify: 208 unit/MockMvc cases and 136 integration tests passed; coverage gates passed.
- Development note: publisher/consumer plumbing was written together with its tests in one cycle; failures found (BUSYGROUP cause chain, XCLAIM signature, duplicate-delivery expectation) were corrected before this checkpoint.
- The production DispatchMessageHandler (rider selection, job claim) remains ACC-019/020.

### ACC-019 — Dispatch Worker and Job Recovery

Priority: P0
Dependencies: ACC-018
Status: VERIFIED

Scope:

- Background worker.
- Durable job claims.
- Processing leases.
- Bounded retries.
- Stale-worker protection.
- Restart recovery.

Acceptance:

- Workers process eligible jobs.
- Competing workers cannot corrupt job state.
- Expired leases are recoverable.
- Stale workers cannot overwrite newer results.

Verification (2026-12-22):

- DispatchWorker claims jobs atomically with a lease (attempt counter incremented per claim), releases claims with a lease-token comparison, and applies the documented bounded backoff (2s to 30s cap).
- A recovery scheduler reclaims expired PROCESSING leases and re-signals due jobs onto the stream; duplicate signals are harmless because claims are atomic.
- Tests prove claim exclusivity while a lease is active, reclaim after expiry with a new token, rejection of a stale worker's release, lease recovery to PENDING, and due-job listing.
- `DispatchJobStoreIT`: 5 tests; `DispatchWorkerIT`: 3 tests; `DispatchWorkerTest`: 1 unit test. Full verify: 210 unit/MockMvc cases and 143 integration tests passed; coverage gates passed.
- Rider selection and offer creation arrive with ACC-020; until then the worker releases jobs to WAITING_FOR_RIDER with backoff instead of spinning.
- A flaky @MockitoBean-based 503 test was replaced with a deterministic handler unit test after reproducing context-order interference.

### ACC-020 — Candidate Selection and Offer Creation

Priority: P0
Dependencies: ACC-016, ACC-019
Status: VERIFIED

Scope:

- Nearby rider discovery.
- Distance ordering.
- Eligibility filtering.
- Capacity checks.
- Offer creation.
- Deterministic tie-breaking.
- No-candidate retry behavior.

Acceptance:

- Nearest eligible rider is selected.
- Offline and unavailable riders are excluded.
- Capacity constraints are respected.
- Duplicate actionable offers are prevented.

Verification (2026-12-22):

- Candidate selection orders deterministically by distance then rider identifier and excludes offline, unavailable, disabled, capacity-exhausted and already-attempted riders.
- Offer creation persists a 30-second PENDING offer with attempt number and distance, marks the job OFFER_PENDING and releases the lease; the partial unique index backs the duplicate guard.
- ORDER_ACCEPTED messages idempotently create the dispatch job and drive the same flow; the outbox routes order-accepted events to the dispatch stream.
- No candidate returns the job to WAITING_FOR_RIDER with bounded backoff.
- `DispatchAssignmentIT`: 5 tests; `DispatchWorkerIT`: 4 tests; `RiderEligibilityIT`: 5 tests. Full verify: 210 unit/MockMvc cases and 150 integration tests passed; coverage gates passed.
- Rider-facing offer retrieval and expiration remain ACC-021.

### ACC-021 — Offer Retrieval and Expiration

Priority: P0
Dependencies: ACC-020
Status: VERIFIED

Scope:

- GET rider offers.
- Mandatory evaluator response.
- 30-second expiration.
- Expiration processing.
- Redispatch to next eligible rider.

Acceptance:

- Only actionable offers are returned.
- Expired offers are excluded.
- Expiration triggers another eligible attempt.
- Duplicate expiration effects are prevented.

Verification (2026-12-22):

- GET /api/riders/{id}/offers is RIDER-only and owner-scoped; it returns only PENDING offers whose expiry is still in the future, ordered by creation time and identifier, with the mandatory offer_id/order_id fields plus permitted extras.
- A scheduled expiration processor locks due offers with SKIP LOCKED, expires them conditionally, moves the job to WAITING_FOR_RIDER and persists a DISPATCH_REQUESTED outbox event in the same transaction.
- Repeated expiration runs produce no duplicate effects, and the next worker cycle creates the next offer for the next eligible rider (attempt 2).
- `OfferApiIT`: 5 tests; `OfferExpirationIT`: 4 tests. Full verify: 210 unit/MockMvc cases and 159 integration tests passed; coverage gates passed.

### ACC-022 — Atomic Offer Acceptance

Priority: P0
Dependencies: ACC-021
Status: VERIFIED

Scope:

- Offer acceptance endpoint.
- Canonical database lock ordering.
- Final expiration validation.
- Assignment uniqueness.
- Rider capacity enforcement.
- Idempotent successful acceptance.

Acceptance:

- Valid offers create assignments.
- Late acceptance is rejected.
- Competing accepts cannot double-assign orders.
- Rider capacity cannot be exceeded.
- Successful replays do not create duplicate assignments.

Verification (2026-12-22):

- Acceptance acquires locks in the canonical order (order, rider, dispatch job, offer) and revalidates ownership, pending state, expiration with a fresh time reading, order state, assignment uniqueness, rider availability/freshness and capacity after the locks.
- Valid offers create an ACTIVE assignment, consume rider capacity under the rider lock, mark the offer accepted and the job assigned, and persist a RIDER_ASSIGNED outbox event atomically; the active-assignment partial unique index remains the final safeguard.
- Successful replays return the same assignment without new effects.
- Real concurrent transactions verify: duplicate concurrent accepts produce one assignment; two accepts by a capacity-one rider produce one success and one capacity conflict; an acceptance that waits past offer expiry is rejected.
- A stale-entity race found in development (pre-lock read caching the offer) was fixed by using an identifier projection before locking; the race test now passes.
- `OfferAcceptanceIT`: 10 tests; `OfferAcceptanceConcurrencyIT`: 3 tests. Full verify: 210 unit/MockMvc cases and 172 integration tests passed; coverage gates passed.
- Assigned-rider pickup/delivery and capacity release remain ACC-023 (ACC-011-B stays open until then).

### ACC-023 — Assignment Lifecycle and Capacity Release

Priority: P0
Dependencies: ACC-022
Status: VERIFIED

Scope:

- Rider assignment retrieval.
- Pickup authorization.
- Delivery completion.
- Eligible cancellation.
- Atomic capacity release.
- Assignment termination history.

Acceptance:

- Only assigned riders perform permitted transitions.
- Delivery releases capacity.
- Eligible cancellation releases capacity.
- Repeated termination cannot release capacity twice.
- Terminal orders retain no invalid active assignments.

Verification (2026-12-22):

- Assigned riders can complete pickup and delivery; unassigned riders are concealed (404) and other roles are rejected (403).
- Delivery and eligible cancellation terminate the active assignment atomically and release rider capacity exactly once (verified by repeated requests and counter assertions).
- Terminal orders retain no ACTIVE assignment; termination records status, ended_at and reason.
- Rider assignment retrieval is owner/admin-scoped with bounded pagination.
- An order-module port implemented by dispatch keeps the lifecycle independent of dispatch internals (no circular module dependency).
- `OrderLifecycleRiderIT`: 5 tests; `RiderAssignmentApiIT`: 4 tests. Full verify: 213 unit/MockMvc cases and 183 integration tests passed; coverage gates passed.
- Outstanding-offer invalidation on cancellation and dispatch-job reconciliation remain tracked for the tracking/dispatch milestones.

Milestone gate: M4 verified, including assignment-dependent M2 behavior.

---

## 14. Milestone G — Real-Time Tracking

### ACC-024 — Tracking Event Infrastructure

Priority: P0
Dependencies: ACC-023
Status: VERIFIED

Scope:

- Order status notifications.
- Assignment notifications.
- Rider location notifications.
- Payment notifications.
- Redis Pub/Sub integration.

Acceptance:

- Events originate from actual state changes.
- Uncommitted business state is not published as final.
- Events are associated with correct orders.

Verification (2026-12-22):

- Committed order events fan out to the tracking Pub/Sub channel from the transactional outbox; dispatch-routed events are additionally delivered to the durable stream (idempotent repetition documented in the architecture).
- Rider location notifications are published only after the authoritative atomic Redis write succeeds and include rider id, coordinates, sequence and server timestamp.
- A rolled-back order event is never published: no outbox row survives, and no channel message for that order was observed within a bounded wait.
- `TrackingEventIT`: 3 tests using a real Redis Pub/Sub subscriber, plus updated publisher unit tests. Full verify: 213 unit/MockMvc cases and 186 integration tests passed; coverage gates passed.

### ACC-025 — Authenticated SSE Tracking

Priority: P0
Dependencies: ACC-024
Status: VERIFIED

Scope:

- GET order tracking.
- Resource authorization.
- Initial snapshot.
- Live event delivery.
- Heartbeats.
- Connection cleanup.
- Reconnection behavior.

Acceptance:

- Authorized clients receive current state.
- Unauthorized subscriptions are rejected.
- Live updates are delivered.
- Disconnected subscriptions are cleaned up.
- Terminal orders stop unnecessary streaming.

Verification (2026-12-22):

- GET /api/orders/{id}/track authorizes through the shared OrderAccessPolicy before the stream begins; unauthorized actors receive JSON 401/404.
- An initial authoritative snapshot (status, payment, rider, fresh rider position, order version) is sent on connect; reconnecting clients recover from the snapshot (no durable replay promised).
- Live order and rider-location notifications rebuild the snapshot before delivery, so duplicates or lost messages cannot corrupt client state.
- Heartbeats are sent by a single scheduler over all emitters; completion, timeout and error unregister subscriptions; terminal orders receive the final snapshot and the stream closes.
- `OrderTrackingIT`: 10 tests. Full verify: 213 unit/MockMvc cases and 198 integration tests passed; coverage gates passed.
- ETA remains null until ACC-026.

### ACC-026 — ETA Calculation

Priority: P0
Dependencies: ACC-016, ACC-023
Status: VERIFIED

Scope:

- Haversine distance calculation.
- Configured road-distance approximation.
- Preparation estimate.
- Pickup and delivery stages.
- Missing and stale location handling.

Acceptance:

- ETA reflects the current lifecycle stage.
- Invalid or missing location produces controlled results.
- Completed orders have no remaining delivery duration.
- Estimates are not presented as guaranteed arrival times.

Verification (2026-12-22):

- EtaCalculator implements Haversine distance with configurable road factor, speed, preparation and pickup buffer; before pickup it uses max(pickup travel, remaining preparation) plus the delivery leg, after pickup only the delivery leg.
- Delivered orders report zero remaining minutes; cancelled orders or missing rider location report UNAVAILABLE with null minutes; stale locations are flagged STALE without presenting them as fresh; results are never negative.
- Estimated arrival timestamps derive from the estimate, and the method is labelled HAVERSINE_ESTIMATE (an estimate, not a guaranteed arrival).
- Snapshots expose eta_minutes, estimated_arrival_at and eta_availability.
- `EtaCalculatorTest`: 8 unit tests; tracking ITs verify AVAILABLE and UNAVAILABLE snapshots. Full verify: 223 unit/MockMvc cases and 198 integration tests passed; coverage gates passed.

### ACC-027 — Tracking Reliability and Ordering

Priority: P0
Dependencies: ACC-025, ACC-026
Status: VERIFIED

Scope:

- Order version handling.
- Location sequence handling.
- Snapshot reconciliation.
- Offline rider notifications.
- Bounded subscriber resources.
- Authentication expiration handling.

Acceptance:

- Older events cannot regress current state.
- Reconnection restores authoritative state.
- Slow subscribers cannot exhaust unbounded resources.
- Cross-order data leakage is prevented.

Verification (2026-12-22):

- Every notification rebuilds the authoritative snapshot, so older or duplicate events cannot regress state; snapshots carry the order version and rider location sequence for client reconciliation.
- Reconnection receives a fresh authoritative snapshot (verified).
- Subscriptions are bounded per order (configurable maximum) with a controlled 503 TRACKING_UNAVAILABLE when exceeded; each connection has a server timeout.
- Connections are closed when their authentication expiry passes, checked on the heartbeat tick.
- Rider-offline notifications reach subscribers of the rider's assigned order after stale GEO cleanup publishes the offline event (atomic cleanup rechecks the latest update).
- Subscriptions are keyed per order, preventing cross-order leakage (verified in the tracking ITs).
- `OrderTrackingIT`: 11 tests; registry and heartbeat unit tests; `RiderLocationStoreIT` updated for cleanup identifiers. Full verify: 227 unit/MockMvc cases and 200 integration tests passed; coverage gates passed.
- Milestone gate: M5 verified.

Milestone gate: M5 verified.

---

## 15. Milestone H — AI Support and Operations

### ACC-028 — Deterministic Delay Classification

Priority: P0
Dependencies: ACC-023, ACC-026
Status: VERIFIED

Scope:

- Delay thresholds.
- Order lifecycle evidence.
- Dispatch delay evidence.
- Rider freshness evidence.
- Deterministic reason precedence.

Acceptance:

- Supported delay categories are classified correctly.
- Identical inputs produce consistent classifications.
- Missing evidence does not produce fabricated causes.

Verification (2026-12-22):

- DelayClassifier is a pure deterministic function over collected evidence with fixed precedence: payment, restaurant acceptance, preparation, offer timeout, no rider available, dispatch delay, rider offline, pickup, delivery.
- DelayEvidenceCollector gathers lifecycle timestamps, active assignment, rider freshness, pending offer expiry, last dispatch failure reason and expected delivery duration from authoritative state.
- Categories use the API contract's external reason names; thresholds are configurable (5/5/20/2/10/5 minutes).
- Terminal orders report NONE; inconsistent or unknown evidence reports INSUFFICIENT_DATA instead of an invented cause.
- `DelayClassifierTest`: 14 unit tests covering every category, precedence, terminal and insufficient-data cases; `DelayClassificationIT`: 2 integration tests.
- Full verify: 241 unit/MockMvc cases and 202 integration tests passed; coverage gates passed.

### ACC-029 — Authorized AI Tools

Priority: P0
Dependencies: ACC-028
Status: VERIFIED

Scope:

- Order information tool.
- Payment status tool.
- Dispatch status tool.
- Rider tracking tool.
- ETA tool.
- Delay classification tool.
- Administrative delayed-order tool.

Acceptance:

- Tools retrieve actual application data.
- Every tool enforces authorization.
- Model-generated identity values cannot override authenticated identity.

Verification (2026-12-22):

- Seven read-only tools implemented: order details, payment status, dispatch status, rider tracking, delivery estimate, delay classification and admin delayed-order listing.
- Every order-scoped tool resolves the order through the shared OrderAccessPolicy using an immutable SupportContext derived from the authenticated principal; unrelated actors receive concealed 404s.
- Identity and role are never method arguments: tools accept only resource identifiers, so model output cannot override the authenticated identity.
- Delayed-order listing requires ADMIN and is bounded to 50 results.
- `SupportToolsIT`: 9 integration tests covering actual data, concealment for every tool, assigned-rider access, ETA/delay results, admin restriction and missing-location handling.
- Spring AI model wiring and tool registration remain ACC-030 (blocked on AI provider credentials, B-003). Full verify: 243 unit/MockMvc cases and 211 integration tests passed; coverage gates passed.

### ACC-030 — Spring AI Support Integration

Priority: P0
Dependencies: ACC-029
Status: IN_PROGRESS

Progress (2026-12-22):

- ACC-030-A is VERIFIED: POST /api/support/ask validates and bounds the question, resolves the immutable SupportContext from the JWT, invokes the model through Spring AI ChatClient with the authorized tool adapter, enforces a virtual-thread timeout, and returns an explicitly identified deterministic fallback when the model is disabled, fails or times out.
- Tool identity flows exclusively through ToolContext (never model arguments); tools_used reports only tools actually executed by the adapter.
- Ordinary tests use deterministic substitutes: no live model call is made. A mocked failing ChatModel verifies the provider-failure path is identified rather than hidden.
- Test evidence: SupportApiIT (6) and SupportProviderFailureIT (1) pass; full verify 243 unit/MockMvc cases and 218 integration tests with coverage gates.
- ACC-030-B is VERIFIED (2026-12-22) with a real Gemini key: the live provider answered through the support endpoint, and a real order question executed getOrderDetails, getRiderTracking and getDeliveryEstimate with grounded facts. The configured model is `gemini-3.5-flash-lite`; `gemini-2.5-flash` returned 404 "no longer available to new users". The milestone M7 AI gate is satisfied for local live verification; deployed verification belongs to ACC-044. A support-gateway ordering defect was fixed: `@ConditionalOnBean` in user configuration was replaced by an `ObjectProvider<ChatModel>` so the gateway is created regardless of auto-configuration ordering (no model still yields the explicit fallback).

Scope:

- AI provider configuration.
- Model integration.
- Tool calling.
- Support request validation.
- Bounded execution.
- Fallback handling.
- POST /api/support/ask.

Acceptance:

- Real provider executes authorized tools.
- Order-specific answers use factual data.
- Prompt injection cannot bypass authorization.
- Provider failures are explicitly identified.
- Genuine live tool calling is demonstrated.

Verification status (2026-12-22): real-provider tool calling is now demonstrated live (B-003 resolved); fallback facts, server-derived identity and provider-failure handling retain deterministic test evidence. Comprehensive model-path prompt-injection resistance is not claimed.

### ACC-031 — Administrative Operations APIs

Priority: P0
Dependencies: ACC-028, ACC-029
Status: DONE

Progress (2026-12-22):

- Added ADMIN-only GET /api/admin/overview, /api/admin/orders and /api/admin/delays. Orders reuse OrderQueryService and the existing collection schema; filters support status, payment_status, creation-time range and bounded pagination.
- Overview aggregates PostgreSQL state; pending_jobs includes PENDING and WAITING_FOR_RIDER. Online riders use the existing Redis location freshness threshold; available riders additionally require availability, enabled rider/account and spare capacity. Durable reads use a read-only repeatable-read transaction; Redis observations are not an atomic snapshot with PostgreSQL.
- Delays reuse DelayClassificationService, scan active candidates in stable batches of 100, filter by primary reason before pagination, and return exact totals without retaining all result DTOs. Time filters refer to order creation. Delay duration is whole minutes beyond the classifier threshold (dispatch threshold for NO_RIDER_AVAILABLE); RIDER_OFFLINE is null because current evidence lacks a last-seen timestamp. No duration is invented.
- TDD: 5 API tests failed on missing routes after correcting fixture timestamp binding; 2 duration tests failed expected-value assertions before implementation. GREEN and refactor verified with full Maven clean verify: 245 unit/MockMvc cases, 227 integration tests, no failures/errors/skips, JaCoCo gates passed. OperationsApiIT includes 9 scenarios, including actual database metrics, dispatch/assignment changes, role denial, rider eligibility, invalid filters and a delay beyond the first 100 candidates.
- No schema or infrastructure changes. Classification scans still perform per-order evidence queries; workload performance is not yet measured. ACC-030-B/B-003 and previously recorded cancellation/dispatch reconciliation gaps remain open; ACC-031 does not verify the overall M7 gate.
- Checkpoint c7bcd3a pushed to origin/main; exact-commit CI run 51065786550 succeeded.

Scope:

- Operational overview.
- Order filtering.
- Delayed-order listing.
- Actual dispatch and rider metrics.
- Administrative authorization.

Acceptance:

- Operational metrics reflect actual state.
- Delay results match deterministic classification.
- Unauthorized access is rejected.

Milestone gate: M7 verified.

---

## 16. Milestone I — Evaluation and Backend Acceptance

### ACC-032 — Evaluation Actor Generation

Priority: P0
Dependencies: ACC-006, ACC-015
Status: DONE

Progress (2026-12-22):

- POST /api/eval/actors is registered only with EVAL_ENABLED=true; default mode has no provisioning controller/service and returns 404 even for administrators. Only the exact POST path is public; ordinary authorization is unchanged.
- Persists unique users and actor profiles, issues tokens through TokenService, uses requested rider capacity, and returns the exact unwrapped riders/restaurants/customers response. Password hashes are deliberately unusable; no shared evaluation login password or bulk password hashing.
- Owner approved initialization option 1: riders start available with a fresh location at near, using normal Redis writes and expiry; restaurants use the same coordinates. No perpetual-online or dispatch bypass. Existing Lua already preserves full-range latitude metadata without clamping into Redis GEO; polar GEO discovery remains an existing limitation (B-006), not a provisioning failure.
- Validates nested coordinates, required non-negative integer counts, positive integer capacity, and at most 1000 total actors. Fractional/string-coerced/overflowing integers are rejected before persistence. Default token lifetime is 1800 seconds; evaluation deployments must keep JWT_EXPIRATION_SECONDS longer than setup plus workload.
- A PostgreSQL transaction covers provisioning. Initial Redis IDs are registered for request-scoped cleanup on rollback, including writes whose response was lost. Redis cleanup failure is logged without replacing the original failure; no durable rider record remains eligible. PostgreSQL and Redis are not claimed to share an atomic transaction.
- TDD: initial focused run had 7 expected HTTP-status assertion failures (missing endpoint/public path), 1 passing test, and no setup errors. GREEN and additional failure/boundary coverage pass. Final clean verify: 245 unit/MockMvc cases and 241 integration tests, no failures/errors/skips; line coverage 93.87%, branch coverage 86.59%. The 14 evaluation ITs include committed provisioning, 100-rider/10-restaurant/100-customer workload, 1000-actor request, ordinary JWT access/ownership, disabled mode, polar metadata and partial-write rollback.
- README usage, approved initialization policy in API_CONTRACT, and justified test scenarios updated. No schema or dependency changes. ACC-030-B/B-003 and cancellation/dispatch reconciliation gaps remain open; next task ACC-033 must address the dispatch verification gaps.
- Checkpoint 6bd186e pushed to origin/main; exact-commit CI run 51069568184 succeeded.

Scope:

- Environment-controlled evaluation endpoint.
- Bulk actor provisioning.
- Valid JWT generation.
- Requested rider capacity.
- Nearby restaurant coordinates.
- Exact mandatory response structure.

Acceptance:

- Endpoint is disabled by default.
- Evaluation configuration enables it.
- Requested actor counts are created.
- Returned tokens work with ordinary APIs.
- Required response fields match the evaluator contract.

This task may be completed earlier to support integration testing.

### ACC-033 — Dispatch Concurrency and Recovery Verification

Priority: P0
Dependencies: ACC-023
Status: DONE

Progress (2026-12-22):

- Added `DispatchConcurrencyIT` (8 real-PostgreSQL races with committed fixtures, separate transactions, latches and fresh-context final assertions): five simultaneous accepts against rider capacity two; acceptance versus cancellation; repeated concurrent delivery; two orders releasing one rider's capacity; concurrent worker claims; expired-lease reclaim with stale-worker rejection; concurrent outbox publishers; concurrent direct active-assignment inserts.
- Defect found and fixed (RACE-18): the rider access check loaded the `Rider` entity, so a later pessimistic rider lock in the same transaction could throw `ObjectOptimisticLockingFailureException` during concurrent capacity release (observed HTTP 500). `isAssignedRider` now uses an existence projection (`existsByOrderIdAndStatusAndRiderUserId`) that materializes no entities. The race then returned two successful deliveries with a consistent counter.
- RACE mapping with concurrent evidence: RACE-01/02 OrderCreationConcurrencyIT; RACE-03/04/11 PaymentWebhookConcurrencyIT (different events and cancellation-versus-payment added); RACE-05/08/17 OfferAcceptanceConcurrencyIT; RACE-06/07/09/10/13/14/16/18 DispatchConcurrencyIT; RACE-12 DispatchStreamConsumerIT; RACE-15 RiderLocationStoreIT.
- REC mapping relevant to dispatch: REC-01 DispatchOutboxIT rollback; REC-02/11/18 DispatchStreamConsumerIT; REC-03 OutboxPublisherIT; REC-05/06/15 DispatchJobStoreIT plus the concurrent reclaim test; REC-16 SupportProviderFailureIT; REC-17 OrderLifecycleConcurrencyIT lock-timeout test. REC-04, REC-07 to REC-10 and REC-14 retain only partial or unit-level evidence and are not claimed as end-to-end verified.
- Integrity queries from TESTING 10.7 run scoped to each test's fixtures after every race: no multiple active assignments, capacity violations, counter mismatches or terminal orders with active assignments.
- TDD: the first run had 2 failing races (RACE-18 optimistic-lock 500; outbox stream assertion) and 2 cleanup FK errors, which drove the defect fix and fixture correction. Final clean verify: 245 unit/MockMvc cases and 251 integration tests, no failures/errors/skips; JaCoCo gates passed.

Scope:

- Real PostgreSQL race tests.
- Capacity contention.
- Expiration races.
- Cancellation races.
- Duplicate message recovery.
- Worker restart recovery.
- Database integrity assertions.

Acceptance:

- Zero double assignments.
- Zero capacity violations.
- Zero assignment counter inconsistencies.
- No invalid terminal assignments.
- Required recovery scenarios pass.

Mandatory requirement: G1.

### ACC-034 — Mandatory Simulator

Priority: P0
Dependencies: ACC-027, ACC-032, ACC-033
Status: DONE

Progress (2026-12-22):

- Added a dependency-free Node.js 24 simulator under `simulator/`: CLI configuration with scenario presets (smoke, mandatory, evaluation, contention), actor provisioning through the evaluation endpoint, HMAC-signed payment events, order generation at a configurable arrival rate, five-second rider heartbeats, offer polling and concurrent acceptance, pickup/delivery completion, configurable ignored offers and offline riders, seeded randomness, bounded concurrency, per-operation latency percentiles and an honest JSON report. It uses only public HTTP endpoints and never touches the database.
- Safety: remote targets require `--allow-remote`; tokens and the webhook secret are never written to reports; unfinished or failed work is reported as such with actual HTTP status counts.
- Unit tests (`node --test`): 9 passed covering the mandatory preset, option overrides, invalid configuration, concurrency limiting, percentiles, failure accounting and payment signing.
- Executed against the local backend (real PostgreSQL 17 and Redis 8.2, `EVAL_ENABLED=true`): the mandatory scenario provisioned 100 riders, 10 restaurants and 100 customers, then processed 200 orders at 10/s. Result: 200 created, paid, accepted, ready, assigned, picked up and delivered; 0 HTTP failures; integrity counters all zero (0 double assignments, 0 capacity violations, 0 counter inconsistencies, 0 invalid terminal assignments). Duration and latency percentiles are in the generated report.
- Independent final database integrity queries after the run: active-assignment duplicates, capacity violations, rider counter mismatches and terminal orders with active assignments all returned zero; completed assignments equal delivered orders (210 = 210 including earlier smoke runs), and no order has multiple assignments.
- The backend CI workflow does not execute the simulator; its evidence is the recorded mandatory run. Evaluation scenario (300 orders) remains ACC-035.

Scope:

- Configurable simulator.
- Actor provisioning.
- Signed payment events.
- Order generation.
- Rider heartbeat updates.
- Offer polling and acceptance.
- Delivery completion.
- Result reporting.

Acceptance:

- 200 orders and 100 riders are exercised.
- Actual HTTP endpoints are used.
- Results include latency and integrity metrics.
- No fabricated success is reported.

Mandatory requirement: G2.

### ACC-035 — Evaluation Workload Verification

Priority: P0
Dependencies: ACC-034
Status: DONE

Progress (2026-12-22):

- Executed the evaluation scenario through the simulator against the local backend: 100 riders, 10 restaurants, 100 customers, 300 orders at 2.5 orders/s. Measured submission window: 119.6 seconds (the required two-minute window).
- Result: 300 created, paid, accepted, ready, assigned, picked up and delivered; 0 HTTP failures; integrity counters all zero (0 double assignments, 0 capacity violations, 0 counter inconsistencies, 0 terminal-assignment violations).
- Capacity and backlog were measured rather than assumed: peak active assignments 5 of 200 total rider capacity, peak assignment backlog 45 orders, final backlog 0. Capacity was recycled across 300 deliveries while never exceeding the 200-assignment ceiling.
- Latency percentiles (ms, p50/p95/p99): createOrder 12.7/18.2/28.1, paymentWebhook 13.2/18.7/26.4, acceptOffer 19.9/28.9/39.5, pickupOrder 12.6/16.5/33.6, deliverOrder 16.5/21.7/30.0, listOffers 9.3/23.2/37.6, heartbeat 25.7/37.6/49.1.
- Independent database integrity queries after the runs: no multiple active assignments, no capacity violations, no rider counter mismatches, no terminal orders with active assignments, and no order with multiple assignments; 810 completed assignments equal 810 delivered orders across all simulator runs.
- Added measured workload fields (submission window, peak/final backlog, peak active assignments, total capacity) to the simulator report; the earlier mandatory run was already recorded. Backend CI does not execute the simulator.

Scope:

- 300 orders.
- 100 riders.
- Two-minute submission window.
- Concurrent offer acceptance.
- Capacity recycling.
- Backlog measurement.
- Integrity verification.

Acceptance:

- Required workload is executed.
- Double assignments remain zero.
- Capacity violations remain zero.
- Unexpected errors are reported.
- Actual completion and backlog are recorded.

Do not assume 300 simultaneous assignments are possible with total capacity 200.

### ACC-036 — Backend Contract and Regression Gate

Priority: P0
Dependencies: ACC-030, ACC-031, ACC-033, ACC-035
Status: VERIFIED

Progress (2026-12-22):

- Full backend regression: Maven clean verify passed - 245 unit/MockMvc cases and 251 integration tests, no failures, errors or skips; JaCoCo line coverage 93.78% (minimum 90%) and branch coverage 86.59% (minimum 85%).
- Mandatory contract coverage: every endpoint in the mandatory evaluator registry is implemented and exercised by tests - order creation/status/retrieval, SSE tracking, rider location, offers/acceptance, signed payment webhook, evaluation actor generation (exact field names asserted), support ask and public OpenAPI docs. ErrorHandlingIT verifies /v3/api-docs and /docs are publicly reachable. Supporting endpoints are covered by their feature ITs.
- Security: authentication, role and ownership tests pass across auth, orders, riders, dispatch, support, operations and evaluation; evaluation actor generation remains disabled by default and cannot be reached by ordinary roles.
- Concurrency: the ACC-033 race suite (RACE-01 to RACE-18 with concurrent evidence) and integrity assertions pass within the regression run.
- Dependency review: no used-undeclared or unused-declared dependencies. Runtime tree resolves no SNAPSHOT artifacts. Versions align with ENGINEERING baselines (Spring Boot 4.1.4, Spring AI 2.0.4, SpringDoc 3.2.1, Testcontainers 2.0.5, Java 25). Jackson 3.1.9 (Boot 4) coexists with transitive Jackson 2.21.9 required by a dependency; they use distinct package namespaces and neither is declared directly, so no conflict was introduced.
- Remaining limitation: M7's live AI provider verification is still blocked by B-003 (no credentials), so genuine model tool calling cannot be part of this gate. This gate does not claim M7 is live-verified.

Scope:

- Full backend regression suite.
- Mandatory API contract tests.
- Security tests.
- Coverage verification.
- OpenAPI documentation.
- Dependency review.
- CI verification.

Acceptance:

- Mandatory backend requirements pass.
- Required coverage thresholds are satisfied.
- Critical concurrency tests pass.
- Evaluator payloads remain compatible.
- Backend CI passes.

Milestone gate: Backend ready for final frontend integration.

---

## 17. Milestone J — Frontend

### ACC-037 — Frontend Foundation and Authentication

Priority: P0
Dependencies: ACC-001, ACC-007
Status: DONE

Progress (2026-12-22):

- Created `frontend/` with React 19.3.1, TypeScript 5.9.3, Vite 8.4.5, Tailwind CSS 4.3.5, React Router 7.18.8, TanStack Query, Lucide icons, Vitest 4.1.12, Testing Library and jsdom; `package-lock.json` committed for reproducible installs. Versions align with the ENGINEERING baselines (frontend dependency gate now resolved).
- Implemented semantic light/dark theme tokens with a persisted theme context and toggle; shared authenticated layout with role-conditional navigation, connection indicator (real browser online state) and logout; minimal reusable Button/Field/Card components.
- Centralized fetch client (no Axios) with typed error contract, in-memory bearer token, and a 401 handler. AuthContext keeps the session in memory only, clears TanStack Query caches on login/logout and on 401, and redirects to login. ProtectedRoute enforces role routing; the backend remains the security boundary.
- Login and customer registration pages validate locally, show loading states, prevent duplicate submissions, keep credential errors generic, and redirect by backend-issued role.
- Tests: 16 passed across login (validation, real-role redirect, generic rejection, duplicate-submit prevention), registration (validation, exact payload, conflict), routing/session (default route, protected redirect, role-only navigation, role mismatch denial, logout clearing state), theme toggle and HTTP client. Coverage: 95% lines (minimum 75%), 84.4% branches. `npm run build` (tsc + Vite) passed.
- Live verification through the Vite dev proxy against the real backend: customer registration, login (Bearer, 1800 s) and /api/auth/me returned the same actor; /api/auth/me without a token returned 401. The Vite proxy avoids cross-origin development since the backend has no CORS configuration.
- Backend CI does not build or test the frontend; frontend verification is local (`npm test`, `npm run build`).

Scope:

- React and TypeScript initialization.
- Tailwind CSS.
- Shared layout.
- Light and dark themes.
- HTTP client.
- Authentication context.
- Protected routing.

Acceptance:

- Frontend builds.
- Actual backend authentication works.
- Role navigation is correct.
- Logout clears protected state.
- Theme switching works.

### ACC-038 — Customer and Restaurant Workflows

Priority: P0
Dependencies: ACC-013, ACC-037
Status: VERIFIED

Progress (2026-12-22):

- Customer: restaurant discovery with server search/availability filters, restaurant-scoped order entry (amount, delivery coordinates, address), server-paginated order history with status filter, order details with lifecycle timestamps, cancellation with confirmation, and a dashboard using the real scoped order query. Restaurant: scoped order dashboard, order list and details with only lifecycle-permitted actions (accept only when paid, mark ready, cancel where legal).
- Idempotent submission keeps one key and identical payload for retries after network errors; fields lock until the user deliberately abandons the attempt. Only a successful response navigates; conflicts refresh authoritative state and never show optimistic success.
- Defects found and fixed by the new tests/live check: real routes were not wrapped in role-specific guards; a late 401 from a signed-out identity could clear a newer session; a saved destination from a previous role was followed after a different role signed in. Each fix has a regression test.
- Tests: 32 frontend tests passed (16 new workflow scenarios plus guard/session/401 regressions); coverage 93.98% lines and 86.66% branches (minimum 75%); production build passed.
- Live browser verification against the isolated local stack (real backend, PostgreSQL 17 and Redis 8.2): customer login, discovery, actual order creation, details, backend-scoped history, unpaid-order acceptance hidden, signed payment enabling acceptance, external cancellation reflected by polling, role navigation and logout without persisted tokens. The 409 conflict UI path is covered by component tests and backend integration tests rather than a live race.
- Added a frontend CI job (Node 24, `npm ci`, coverage tests, type check and build). Verification used a disposable database and Redis namespace, now removed; no fixtures remain in the ordinary development database.

Scope:

- Restaurant discovery.
- Order creation.
- Order history.
- Order details.
- Restaurant dashboard.
- Legal lifecycle actions.

Acceptance:

- Customer creates actual orders.
- Idempotent retries preserve request identity.
- Restaurant sees its own orders.
- Unpaid orders cannot be accepted.
- Lifecycle conflicts are handled.

### ACC-039 — Rider Workflows

Priority: P0
Dependencies: ACC-023, ACC-037
Status: DONE

Progress (2026-12-22):

- Rider dashboard from backend state: online vs available shown separately, capacity/active/remaining counters, last location time, availability toggle, location sharing, pending-offer and active-assignment summaries with role-scoped navigation.
- Location sharing supports actual device geolocation (permission requested only when started) and clearly labeled simulation, posts every five seconds, never overlaps requests, stops on unmount/logout, and surfaces failures. The interval is a default parameter so the loop is tested in isolation without weakening the production five-second cadence.
- Offer polling is bounded to two seconds while the rider screen is mounted; the countdown derives from the server `expires_at`, expired offers are disabled, acceptance refreshes offers/assignments/profile through query invalidation, and conflicts display the backend reason without local capacity arithmetic.
- Assignments remain independently manageable: pickup is enabled only for a READY active assignment, delivery only after pickup, and conflicts refresh authoritative state.
- Tests: 12 rider tests (dashboard/availability, countdown/acceptance refresh, conflict reason, expired offer, device location, location interval/stop, overlap prevention, invalid coordinates, API failure, permission denial, pickup/delivery gating and conflict) plus the full suite: 44 frontend tests passed; coverage 91.82% lines and 84.69% branches; production build passed.
- No live browser run was performed for this task: rider HTTP endpoints are already verified by backend integration tests (RiderApiIT, OfferApiIT, OfferAcceptanceIT, RiderAssignmentApiIT) and the UI is verified by component tests with the exact backend response shapes. This limitation is recorded rather than claimed as live evidence.

Scope:

- Rider dashboard.
- Availability controls.
- Location submission.
- Offer polling.
- Offer countdown.
- Offer acceptance.
- Pickup and delivery actions.

Acceptance:

- Actual rider locations are submitted.
- Offers originate from backend dispatch.
- Capacity reflects backend state.
- Expired and conflicting offers are handled.

### ACC-040 — Live Tracking Interface

Priority: P0
Dependencies: ACC-027, ACC-038, ACC-039
Status: DONE

Progress (2026-12-22):

- Authenticated SSE client implemented over fetch with a bearer token (EventSource cannot send authorization), an incremental parser, bounded exponential-backoff reconnection with snapshot-based recovery, stale-connection detection from heartbeat timestamps, and permanent stop for terminal orders or non-retryable failures.
- State reconciliation enforces forward-only order versions and rider location sequences, ignores events from a non-assigned rider, tolerates unknown events and malformed data, and distinguishes rider-online from rider-available information.
- Tracking page: Leaflet map (rider, pickup and delivery circles), order timeline with current step, ETA with availability labels, rider/payment/last-update panel, and Live/Reconnecting/Stale/Closed/Error indicators. Order details link to tracking for non-terminal orders.
- Defects found by the new tests: terminal events were checked against React state before re-render, so the stream could stay open and reconnect; a retryable `stream_error` did not actually reconnect; an authorization/existence failure kept retrying forever. All three are fixed and covered.
- Tests: 23 tracking tests (parser chunking/CRLF/multi-line data, reconciliation ordering and terminal rules, reconnection recovery, terminal stop, 401 handling, retryable and non-retryable errors, page rendering/staleness/terminal/unauthorized). Full suite: 67 frontend tests passed; coverage 91.62% lines, 83.94% branches; production build passed. Leaflet 1.9.4 and React Leaflet 5.0.0 added from the approved stack.

Scope:

- Authenticated SSE client.
- Tracking map.
- Rider marker.
- Order timeline.
- ETA display.
- Connection indicators.
- Reconnection handling.

Acceptance:

- Actual status and location events are rendered.
- Stale information is identified.
- Reconnection restores state.
- Terminal tracking stops correctly.

### ACC-041 — AI Support and Administrative Dashboard

Priority: P0
Dependencies: ACC-031, ACC-037
Status: DONE

Progress (2026-12-22):

- AI support for customers and administrators through the single authorized /api/support/ask endpoint: suggested role-specific questions, optional order identifier, custom questions, bounded conversation history, duplicate-submission prevention, preserved question after recoverable failure, and plain-text rendering.
- Responses are labeled by source: AI tool-grounded, deterministic fallback (explicitly "AI unavailable", never presented as a successful AI answer), or clarification. Facts, delay classification, tools actually used and generation time are shown only when returned.
- Administrative dashboard from actual backend data: operational overview metric cards (orders, riders, dispatch, payments), server-filtered and paginated operational orders reusing the standard order table, and delay analysis using the same deterministic classification with reason filtering.
- Administrative routes and navigation are role-guarded; a customer reaching an admin route gets the unauthorized page without protected content. The role placeholder page was removed as dead code.
- Tests: 11 new support/admin tests (grounded answer, order identifier propagation, fallback labeling, clarification, failure retention and duplicate prevention, admin suggestions; metrics, server filtering for orders and delays, role protection, query failure). Full suite: 78 frontend tests passed; coverage 92.01% lines, 85.14% branches; production build passed.
- No live browser run for this task: real AI tool calling remains blocked by B-003, and the support/admin backend endpoints are already covered by backend integration tests (SupportToolsIT, SupportApiIT, OperationsApiIT).

Scope:

- Customer AI support.
- Administrative AI support.
- Operational metrics.
- Delayed-order table.
- AI fallback presentation.

Acceptance:

- Real AI support responses are displayed.
- Operational metrics use actual data.
- Fallback responses are clearly identified.
- Administrative access is protected.

### ACC-042 — Frontend Quality and End-to-End Verification

Priority: P0
Dependencies: ACC-038, ACC-039, ACC-040, ACC-041
Status: DONE

Progress (2026-12-22):

- Added ESLint 9 (flat config) with TypeScript, React Hooks and jsx-a11y rules, plus `lint` and `typecheck` scripts. ESLint 10 was rejected because the accessibility plugin does not support it yet; the pinned major is recorded rather than forced.
- Three real React defects found by lint and fixed: render-time ref writes in AuthContext and useOrderTracking, and a synchronous effect state reset in tracking (now derived from the order id). Exhaustive-dependency warning fixed by destructuring; zero lint findings remain.
- Accessibility: jsx-a11y rules active with no findings, semantic landmarks/labels used throughout, tests select by accessible role/name. Keyboard behavior is covered by native controls and labeled form fields; no dedicated axe scan was added.
- Verification: ESLint clean; TypeScript `tsc --noEmit` passed; 78 frontend tests passed; coverage 92.01% lines and 85.23% branches (minimum 75%); production build passed.
- Critical browser workflow executed against the real local stack: customer login, restaurant discovery, actual order creation, order details, live SSE tracking page with connection indicator and timeline, theme switching dark→light→dark, and AI support returning an explicitly labeled deterministic fallback. Rider, restaurant and admin flows were verified in their own tasks.
- Limitations recorded honestly: no automated Playwright E2E suite and no mobile-viewport verification were performed; the browser workflow above and component tests provide the current evidence. Frontend CI runs lint-independent coverage tests and the production build.

Scope:

- Component tests.
- Critical browser workflows.
- Responsive refinement.
- Accessibility checks.
- TypeScript verification.
- ESLint.
- Coverage verification.
- Production build.
- Frontend CI.

Acceptance:

- Critical end-to-end workflows pass.
- Frontend coverage target is satisfied.
- Both themes remain usable.
- Production build succeeds.
- Frontend CI passes.

Milestone gate: Complete integrated application.

---

## 18. Milestone K — Deployment and Submission

### ACC-043 — Deployment Preparation

Priority: P0
Dependencies: ACC-036, ACC-042
Status: VERIFIED

Progress (2026-12-22):

- Added a multi-stage backend Dockerfile (Temurin 25 JDK build via the Maven wrapper, JRE runtime, non-root user, port 8080) and a build-context .dockerignore. The image built and the container reported actuator health UP against PostgreSQL and Redis.
- Production frontend configuration: Vercel SPA rewrite (`vercel.json`) so client routes resolve; `VITE_API_BASE_URL` documented for pointing at the deployed backend.
- Runtime configuration: `spring.data.redis.url` now honours `REDIS_URL`, so a managed Redis URI is usable without code changes. Environment examples already document every required variable; no credential is committed.
- Database migrations: the full Maven verify applies all Flyway migrations to a fresh PostgreSQL 17 container and passed (245 unit/MockMvc, 251 integration tests). A deployment-specific database was not provisioned.
- Limitations at the time: hosting provider compatibility and SSE/Redis behavior through a deployed proxy remained B-004; CORS was still required for the Vercel/Render split origin.
- Subsequent ACC-044 verification: CORS was implemented and verified against the Vercel origin; SSE snapshot and live updates passed through Render; `/docs` serves Swagger UI after the security-path fix. The free Render Key Value plan has no persistence and evicts under memory pressure, so the managed-Redis acceptance is only partially demonstrated (B-004).

Scope:

- Backend Dockerfile.
- Production frontend configuration.
- Environment examples.
- Database migration verification.
- Hosting provider compatibility.
- Managed Redis compatibility.
- Secret configuration.

Acceptance:

- Production artifacts build.
- Deployment configuration is reproducible.
- No credentials are committed.
- Hosting supports required Redis and SSE behavior.

### ACC-044 — Live Deployment

Priority: P0
Dependencies: ACC-043
Status: DONE

Final verification (2026-12-23): deployed `a94f1e5` served health UP, `/docs` 200, evaluation actor generation, order creation, authorized SSE snapshot and JSON 404 for unauthorized SSE. A one-order simulator smoke delivered with zero integrity violations, and Gemini executed a real order tool. Both CI jobs passed for `87c67c1`; the backend runs `a94f1e5`, whose production code is identical (the later commit changes only a test).

Scope:

- Provision PostgreSQL.
- Provision Redis.
- Deploy backend.
- Configure evaluation mode.
- Configure payment webhook secret.
- Configure AI provider.
- Deploy frontend.
- Configure CORS.

Acceptance:

- Backend is publicly accessible.
- Frontend is publicly accessible.
- /docs is accessible.
- Database migrations succeed.
- Evaluation actor generation works.
- Background dispatch remains operational.
- Real AI provider is accessible.

Deployment investigation (2026-12-23): Vercel serves the frontend and its production bundle points to Render. Initial Render startup failed because local PostgreSQL credentials were configured for Neon; corrected credentials allowed all six Flyway migrations to complete. A deployed one-order simulator smoke completed payment, dispatch, pickup and delivery in 51.8 seconds with zero reported integrity violations. An authorized SSE request received its snapshot and a live cancellation update. A focused Gemini request executed `getOrderDetails` with actual order data in 19.2 seconds; a broader request timed out and fell back. Fixes for Swagger UI access, SSE error negotiation and AI source/grounding passed Maven clean verify (245 unit and 259 integration tests, coverage gates met), isolated image startup and GitHub CI. Render deployed commit 2fc1473; health is UP, `/docs` returns 200, an unauthorized SSE request returns JSON 404, and a general model response is labeled `AI_GENERAL`. Mandatory-scale workloads remain outstanding. The free Redis instance has persistence disabled and an allkeys-LRU eviction policy, so dispatch durability is not established. The Gemini key and evaluation webhook secret were exposed in prior session output and require coordinated rotation.

Frontend deployment investigation (2026-12-23): browser registration and login succeeded, but initial protected requests after navigation omitted the JWT and received 401; retry succeeded with the token. A StrictMode routing regression reproduced the navigation-related authentication bridge race. The fix passed lint, typecheck, production build and all 79 frontend tests (91.76% statement coverage). Vercel deployed commit c530ec7; a fresh browser registration, login and restaurant discovery succeeded, with JWTs on the first orders and restaurant requests.

Post-fix smoke: Render commit 2fc1473 completed a one-order payment-to-delivery simulator run in 12.8 seconds with zero simulator-reported integrity violations. Repeating an order idempotency key returned the same order, and the original and duplicate signed webhook returned 200 with the order remaining paid. A post-fix Gemini request executed `getOrderDetails` and returned the actual order status. These checks do not establish the mandatory 200/300-order performance, database-wide integrity, full recovery, or complete four-role browser workflows.

Infrastructure optimization audit (2026-12-23):

- Full Maven verify passed: 248 unit tests, 264 integration tests, coverage gates met (95.05% lines, 87.26% branches).
- Dispatch lease safety: `DispatchAssignmentService` previously ignored the result of `markOfferPending`, allowing a worker whose lease had expired or been reclaimed to commit an offer. It now flushes the offer, requires a `PROCESSING` lease that is still unexpired (`clock_timestamp()`), and rolls the transaction back otherwise. Two PostgreSQL concurrency tests reproduced the defect before the fix.
- Stream recovery: pending deliveries had no production recovery caller. `DispatchStreamConsumer.recoverAbandonedMessages` now reclaims deliveries idle beyond the 30-second dispatch lease. `DispatchPendingRecoveryIT` reproduced the unrecovered delivery, then verified automatic reclaim and acknowledgment.
- Disposable Redis: `RedisLossRecoveryIT` restarts a dedicated Testcontainers Redis (fixed published port), confirms complete data loss, and verifies recovery from authoritative PostgreSQL job state after an expired worker lease, with a fresh rider location, replay-safe acceptance and one active assignment. It also verifies bounded stream trimming.
- Retention: acknowledged stream entries are deleted; the dispatch stream is trimmed to a configurable maximum (default 10,000) each recovery pass. Trimming is safe because PostgreSQL job state regenerates trimmed signals on later passes.
- Adaptive polling: dispatch consumption and outbox publication back off from 250 ms to 2 s while idle and reset immediately on work. Idle Redis commands drop roughly eightfold without delaying active dispatch.
- Polar geospatial: updating a rider to an unsupported Redis GEO latitude now removes the previous GEO entry atomically, preventing a stale eligible position. Dispatch at polar latitudes remains unsupported (B-006).
- Upstash evaluation: GEO, Streams/consumer groups (TCP), XCLAIM/XAUTOCLAIM, Lua, Pub/Sub and TLS are supported, but the free plan allows 500K commands/month with eventual consistency. At current schedules, idle `XLEN` and `XTRIM` alone would consume roughly 2.8M commands/month if run continuously, so migration is not justified; Render Key Value (no command quota) remains in use.
- Render free-tier limits: 0.1 CPU/512 MB, spin-down after 15 minutes idle, single instance, ephemeral disk, and a measured 200-260 s application startup. The container JVM measured a 128 MB maximum heap under the 512 MB limit. The free Key Value instance has 25 MB, 50 connections, no persistence and `allkeys-lru`, and may restart or undergo maintenance.
- Vercel serves the static SPA over HTTPS; its build output calls the Render backend directly for REST and SSE. Neon PostgreSQL remains the durable source; its free plan has storage and compute-hour quotas and scales to zero.
- Owner decisions (2026-12-23): keep free hosting plans, do not destructively reset the deployed Redis to `noeviction`, and leave the exposed Gemini key unchanged for now. Deployed 200/300-order workloads were therefore not executed.

### ACC-045 — Final Evaluation and Submission Readiness

Priority: P0
Dependencies: ACC-044
Status: BLOCKED (corrected candidate undeployed; clean 25-run campaign, evaluator access, image publishing, and recovery verification remain unresolved)

Follow-up in progress (2026-12-25): simulator diagnostics now record sanitized
offer-conflict code, request ID, offer ID and client queue/request timestamps;
strict-mode pass now requires zero recorded HTTP failures. Server-side
acceptance conflicts log the code, MDC request ID, offer ID, elapsed time to
the conflict, reference lookup, each lock duration and conflict phase. RED/GREEN
integration coverage checks these log fields. Full `mvnw verify` passed 267
unit and 280 integration tests with coverage gates met; simulator suite passed
21 tests. The isolated Neon child `acciora-acc045-perf` remains non-primary
and was confirmed at 2026-12-25 13:11 UTC to expire at 21:24:47 UTC; no workload
or reset was run in this follow-up. Recheck identity and expiry before any
isolated workload. The replacement credential currently in Altare is not
recognized by the official Groq model-list endpoint (403) or xAI endpoint
(400, incorrect key); no inference request was made and no provider setting
was changed. The running Java process reads the same credential from the
environment file, and its key family was not identifiable as Groq/xAI. Groq's
official docs currently list `openai/gpt-oss-20b` on its Free Plan and support
local function calling, but this does not validate the current credential.
The active candidate and Render share the parent database but use
separate Redis instances; outbox publishers can claim shared events and publish
to different Redis instances, so a validated single-worker handoff remains
required. Render's health endpoint timed out twice during this check, so its
current worker count is unverified. Strict 200/300 repetitions, cold-start
cause, Altare live AI/fallback, and production handoff remain blockers.

Progress (2026-12-23): deployed backend/frontend are public; `/docs` and health are accessible; a one-order dispatch smoke, SSE snapshot/live update and a real Gemini tool call passed; the repository is public. The deployed 200-order mandatory workload was executed on the warm free instance and failed: 200 submitted (19.9s window), 93 delivered, 99 awaiting assignment, 3 not created, 11 failures, zero integrity violations, 1929s elapsed against an 1800s budget (local baseline: 200/200 in 39.5s). The bottleneck is dispatch/assignment throughput on 0.1 CPU, not order creation or integrity. The 300-order workload was not executed because the same infrastructure failed the smaller mandatory workload without a capacity change. A Playwright mobile-viewport (Pixel 5) acceptance test against the deployed frontend passed: customer registration, login, authenticated restaurant discovery, role-guard denial without a session, both theme directions and no horizontal overflow. Outstanding: browser-level four-role workflows (no credentials for restaurant/rider/admin UI logins).

Final deployed workload evidence (2026-12-23, after every retained optimization): six report files (`acciora-deployed-mandatory-2.json` through `-7.json`) record 93/200 (1929 s), 0/200 (1961 s), 0/200 (2012 s), 0/200 at a separate coordinate region (1865 s), 0/200 again (2062 s) and 5/200 (2102 s, after stream backpressure with 200-entry retention). Confirmed and fixed defects: evaluation tokens expiring mid-workload (7,226 and 11,195 heartbeat 401s per run), the simulator accepting offers from earlier runs, dispatch starvation behind repeatedly retried jobs, unbounded recovery signalling into the stream, one lazy-load round trip per offer listing, and stale-worker offer commits. Per-request p50 stayed at about 1.5 s for offer listing and 1.45 s for heartbeats in every deployed run, versus 10 ms and 26 ms locally; 201-actor provisioning takes 26.9 s and startup about 240 s on 0.1 CPU. No further evidence-backed optimization remains within the free-plan and no-reset constraints. The mandatory 200-order workload cannot meet its threshold on this deployment, and the 300-order workload was not executed.

Performance remediation branch checkpoint (2026-12-23): `perf/remediation-and-feasibility` remains uncommitted and undeployed; `9fee121` is the last verified deployed backend SHA, not rechecked through the provider dashboard this session. The local instrumentation, simulator scheduling and critical-path changes have not yet been compared against the deployed baseline under controlled load. Full local backend `mvnw verify` passes (256 unit and 270 integration tests, line 2434/2565, branch 724/850). A trial consumer-group cache failed two stream integration cases when a Redis stream/group disappeared; it was removed and a stream-recreation regression test passes. Redis-loss and pending-delivery recovery integration tests pass, but deployed duplicate-signal volume and worker timings are unavailable; do not infer a recovery throughput improvement or repeat the mandatory workload on this basis. The [official OCI Always Free documentation](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm) currently lists an A1 allowance of 2 OCPUs/12 GB (1,500 OCPU-hours and 9,000 GB-hours monthly), with 200 GB combined boot/block storage; actual home-region capacity, tenancy eligibility and account access are unverified. No OCI resource or isolated deployment was created. Render/Redis/Neon region alignment and application-to-dependency latency remain unmeasured; no service credentials or admin diagnostic token are available in this session. Next: establish an isolated, no-charge candidate environment with owner-provided access and compare capacity before changing the production deployment.

Further remediation checkpoint (2026-12-23): the preceding "uncommitted" note is historical. `f047b4e` (stream-group loss regression) and `2e0d582` (bounded simulator scheduling with missed-deadline reporting) are separately committed and pushed on `perf/remediation-and-feasibility`; `main` and the deployed service were not changed. Full local verification of the remaining working-tree backend passes again (256 unit, 270 integration, coverage gates); simulator 17 tests and frontend 79 tests, lint and build pass. A protected ADMIN diagnostics endpoint, Micrometer timers and cgroup readings exist locally, including read-only `SELECT 1` and Redis PING probes; the instrumentation and speculative backend critical-path changes remain uncommitted and undeployed. Region and deployed dependency round-trip measurements remain unavailable without provider access and an authorized admin token.

Isolated diagnostic capacity experiment (not mandatory acceptance): `deployment/capacity/compose.yaml` ran the current uncommitted backend image with local PostgreSQL 17/Redis 8.2, a 512 MiB memory limit and verified cgroup quotas of 0.1 CPU (10,000/100,000 µs), then temporary 0.25/0.5 CPU quotas. Startup at 0.1 CPU took 217.5 s. Warm open-loop, 100-rider mixed read/heartbeat requests at 0.1 CPU completed 10/s (p95 169 ms) but failed the 300-ms mixed threshold at 20/s (p95 650 ms, zero HTTP errors); cgroup throttling increased by 269 periods over 459 periods during that diagnostic interval. At 0.25 CPU the 120/s mixed request-only stage completed with p95 59 ms, but an isolated 20/s heartbeat stage had p95 525 ms and offer-only 120/s dropped 128 requests with p95 4,716 ms. At 0.5 CPU, 100-rider heartbeat-only and offer-only stages separately completed 120/s without drops or HTTP errors (p95 27 ms and 21 ms respectively). **0.5 CPU is the smallest tested quota meeting both isolated endpoint targets at 120/s, not a verified lower bound or sufficient capacity for the full workload.** Short stages and no dispatch/order creation mean no sustainable mandatory capacity or minimum full-system CPU requirement has been established. Reports are kept outside Git under the approved temporary directory. Do not use these diagnostics as a 200/300-order PASS.

Independent browser work: isolated local backend-issued evaluation tokens can initialize frontend sessions in Playwright by intercepting only the login response; real backend authorization remains active, and this is explicitly **not** password-login coverage. Customer, restaurant and rider browser flows, both themes and desktop/mobile viewports passed locally (6 tests); ADMIN was skipped because no authorized token was available. The existing deployed customer/mobile test remains separately verified. OCI preparation in `deployment/oci/` validates as Compose/Caddy configuration and the referenced image manifests advertise ARM64; no VM, DNS name, isolated Neon branch, backup schedule or production cutover exists. OCI tenancy capacity/eligibility and Render/Redis/Neon regions require owner access.

Full-workload CPU matrix (2026-12-23, diagnostic, isolated local stack): the reviewed backend image ran against local PostgreSQL 17/Redis 8.2 with a 1 GiB memory limit and cgroup quotas of 0.1, 0.25, 0.5, 1 and 2 CPU. Each scenario started from a fresh stack; the unmodified presets were mandatory (200 orders, 100 riders, 10 orders/s) and evaluation (300 orders, 2.5 orders/s), with the unchanged 5 s heartbeat interval, 600/900 s wait timeouts and business rules. Only the infrastructure request timeout was raised to 120 s. Results:

| CPU | Mandatory 200 | Evaluation 300 | Avg cores | Throttled | Peak memory |
|---|---|---|---|---|---|
| 0.1 | FAILED: 0 delivered (197 awaiting, 3 not created), 4,930 missed heartbeats, 34 HTTP 500s | not run | 0.103 | 6,933 periods / 8,355 s | 486 MiB |
| 0.25 | FAILED: 200/200 delivered, zero integrity, 356 missed heartbeats | not run | 0.256 | 4,607 periods / 4,007 s | 578 MiB |
| 0.5 | FAILED: 200/200 delivered, zero integrity, 126 missed heartbeats | not run | 0.516 | 1,403 periods / 975 s | 519 MiB |
| 1 | PASSED: 200/200, zero integrity, 0 missed heartbeats, 82 s | PASSED: 300/300, 124 s | 0.841 | 581 periods / 363 s | 491 MiB |
| 2 | PASSED: 200/200, zero integrity, 0 missed heartbeats, 50 s | PASSED: 300/300, 122 s | 0.975 | 94 periods / 30 s | 494 MiB |

Zero double assignments, capacity violations, counter inconsistencies and terminal-assignment violations were recorded at every allocation, including the failures. At 1 CPU the NFR p95 objectives are still missed (heartbeat 1,162 ms vs 200 ms; offer retrieval 677 ms vs 300 ms; order creation 1,702 ms vs 500 ms; offer acceptance 1,452 ms vs 500 ms; payment webhook 1,449 ms vs 500 ms). At 2 CPU all measured operations meet their objectives except rider location at 206 ms versus a 200 ms objective. The 300-order preset is less demanding because it arrives at 2.5 orders/s. Minimum viable: **1 CPU for functional acceptance, 2 CPU for the NFR latency objectives**; `deployment/oci/compose.yaml` therefore caps the backend at 2 GiB memory and sizes the health-check grace period for the measured 233 s worst-case startup. Host cores are not Ampere A1 cores, so the same matrix must be repeated on the isolated A1 candidate before any cutover. Isolated-stack dependency round trips (PostgreSQL 0.28-0.31 ms, Redis 0.33-0.48 ms) reflect local containers, not the deployed regions.


Deployed dispatch profiling (from the simulator's per-operation metrics, since free instances expose no JVM metrics or shell): `listOffers` (57,520 calls, p50 1.56 s) and `heartbeat` (36,400 calls, p50 1.45 s) dominate request volume; all operations degrade together (a trivial rider profile read is 278 ms), indicating shared CPU/network saturation rather than one slow endpoint. A Hibernate statement-count guard (`RiderQueryEfficiencyIT`) found 3 SQL statements per offer listing; a fetch join on the offer's order reduced it to 2. Rider ownership needs no extra statement because Hibernate returns proxy identifiers without loading. Full verify passed with 248 unit and 266 integration tests and coverage gates met. The deployed mandatory run was repeated on the optimized build: 0/200 delivered (199 awaiting, 1 not created, 10 failures, zero integrity violations) after 1961 s, versus 93/200 after 1929 s before optimization. `listOffers` p50 was 1.64 s versus 1.56 s and `heartbeat` 1.46 s versus 1.45 s, so removing a SQL round trip produced no measurable improvement and the delivery outcome is unstable. Upstream dispatcher polling (100 riders at 1 s) is the dominant request source. Together with the local 200/200 baseline in 39.5 s, this evidence points to shared free-tier saturation rather than a query-level defect. However, the failure breakdown also exposed a confirmed contract defect: 7,226 (first run) and 11,195 (second run) heartbeat requests plus 100 rider-profile requests per run returned 401, because evaluation JWTs used the ordinary 30-minute lifetime while the workloads ran over 32 minutes. The evaluation token lifetime is now a separate configurable value defaulting to four hours (`EVAL_TOKEN_EXPIRATION_SECONDS`), covered by a strengthened `EvaluationActorsIT` (RED: `PT30M`; GREEN after the fix). The zero-delivery regression's remaining contribution and the capacity conclusion require the documented rerun; infrastructure capacity is not yet classified as unavoidable.

Altare isolated candidate verification (2026-12-25): native Ubuntu 24.04 sandbox `acciora-production` in Dallas, 2 GiB RAM, 120% allocated CPU (cgroup limit 1.2 cores), 10 GiB disk, Redis 7.0.15 with AOF/RDB persistence, and Temurin JRE 25.0.5.1. Public HTTPS `https://acciora-api.go.altare.global` was configured for backend port 28683. Health, OpenAPI/Swagger, customer registration/login/me, evaluation actor provisioning, and the four-order simulator smoke passed with zero HTTP failures and zero integrity violations. The unmodified mandatory workload completed 200/200 through delivery with zero integrity violations but missed 69 heartbeat deadlines (p95 heartbeat delay 1,570 ms), so it is not an acceptance pass. The unmodified 300-order evaluation workload completed 300/300 through payment and 281/300 through delivery, leaving 19 awaiting assignment; it had zero HTTP failures and zero integrity violations, but is not an acceptance pass. Runtime diagnostics recorded 36.21 s startup, database RTT 36.75 ms, Redis RTT 3.88 ms, 2 GiB cgroup memory, 1.2 CPU cores, 839 MiB current memory, 528 pending dispatch jobs after the run, and 8,200 recovery signals. A no-cost increase from 120% to 125% CPU was drafted in the dashboard but did not commit; no paid upgrade or payment method was used. Render, Neon, and Vercel remain unchanged. Cutover is blocked pending sufficient free capacity and a clean rerun that satisfies all mandatory completion and latency/deadline gates.

ACC-045 follow-up verification (2026-12-25): Official Altare docs were reviewed. The current platform resource page says 150% Always Free CPU, but this existing account's resource dashboard and Altare's help article both enforce a 125% pool. The earlier 120%→125% save did not occur because the browser pointer action missed the Save control; a later page-level Save returned HTTP 200. The allocation is now 125% (1.25 cores), without spending Bolts or adding a payment method. The account had 138.75 Bolts; two permanent +50% CPU upgrades cost 297 Bolts to create enough pool for 200% allocation, leaving a 158.25-Bolt shortfall. Altare documents free daily rewards (13.33–20) and AFK earnings (up to 30/day); even at the maximum daily earn rate, the shortfall takes at least four days.

An auto-expiring one-day child branch (`acciora-acc045-perf`) was created in the same Neon project for clean isolated runs. Only that child branch was reset between scenarios; the parent branch was not modified. The Altare candidate used separate Redis namespaces, then was returned to the parent DB URL with evaluation mode disabled. At the prior 120% allocation, the clean 200-order run delivered 200/200 in 184.7 s but missed 60 heartbeat deadlines (heartbeat delay p95 2,286 ms; heartbeat interval p95 10,003 ms). At the account's 125% allocation, the final clean 200-order run delivered 200/200 in 179.7 s with zero HTTP failures and zero integrity violations, but missed 85 deadlines (delay p95 2,757 ms; interval p95 10,003 ms); this is not a pass. The final clean 300-order run at 125% passed in 231.1 s: 300/300 delivered, zero missed heartbeat deadlines (delay p95 1,560 ms; interval p95 5,220 ms), zero HTTP failures, zero integrity violations, zero pending jobs, and zero active assignments. Its submission window was 119.6 s. This demonstrates the current 125% allocation handles the 2.5-order/s evaluation scenario but not the 10-order/s mandatory scenario's strict heartbeat deadline gate.

The original 528 pending jobs were not generated by the final clean scenarios: read-only parent-branch inspection found 528 `WAITING_FOR_RIDER` and one `PROCESSING` job, all older than one hour, with 443 due and retry attempts up to 133 (average 46.58). The stream consumer had a 100 ms blocking poll and processed up to 20 records serially. All Spring scheduled tasks also shared the default single scheduler thread. These caused scheduled dispatch work to contend with outbox, recovery, expiration and tracking work. `DispatchJobStore.claim()` also let duplicate signals claim a `WAITING_FOR_RIDER` job before `next_attempt_at`; a new integration test reproduced this defect (RED), then passed after the atomic claim predicate was restricted to due jobs (GREEN). A four-thread scheduled-task pool now permits independent scheduled operations to proceed without changing their transactional or lease-token safeguards. The 300-order isolated run ended with 300 assigned jobs and no pending work, confirming the 19 unassigned orders in the earlier shared-branch workload were not reproduced without the old backlog.

Runtime measurements at 125% showed database pool headroom (10 total connections, 1 active/9 idle, zero pending acquisitions), so Hikari pool size was not the bottleneck. A sampled database RTT was 36.75 ms versus Redis RTT 3.88 ms. During the earlier shared-data run, JVM thread count peaked at 149, dispatch worker timer mean was 189.46 ms, and recovery recorded 8,200 signals; those counters include the old backlog and are not the clean-run baseline. Clean 200-order runs still showed high request latency and CPU throttling; the post-run cgroup limit was `125000 100000` (1.25 cores). A 2-second offer-poll experiment reduced list-offer requests from 7,293 to 4,572 but increased missed deadlines to 165 and raised create-order p95 to 8,194 ms; it was reverted. Staggered heartbeat experiments also failed to eliminate the 200-order misses and were reverted. Thus no simulator scenario values or acceptance thresholds were relaxed.

Backend `mvnw verify` passed 257 unit tests and 271 integration tests with coverage gates met. Simulator `npm test` passed 17 tests. The mandatory workload still fails only its strict heartbeat-deadline gate at the maximum free account allocation. The previous isolated CPU matrix found 1 CPU sufficient for functional completion and 2 CPU required for its NFR latency set, but it used a different local network/DB topology and is not an Altare minimum-capacity measurement. Altare has no free allocation above 125% for this account; reaching 200% requires the two documented Bolt upgrades. No claim is made that 200% is the proven minimum on Altare. ACC-045 remains blocked, with no production cutover.

ACC-045 local optimization follow-up (2026-12-25): freshness checks for up to 50 nearby riders now use one Redis pipeline instead of up to 50 sequential round trips (the `EXISTS` command count is unchanged); empty candidate sets issue no pipeline. Rider heartbeat ownership now compares the authenticated rider with the signed JWT `actor_id`, removing one SQL statement per heartbeat while preserving the cross-rider 404 behavior. Tracking dispatch skips rider-assignment lookup when this instance has no SSE subscribers; reconnects still obtain the authoritative snapshot. RED/GREEN tests cover these changes. Final local `mvnw verify` passed 259 unit and 272 integration tests with coverage gates; simulator `npm test` passed 18 tests. No post-change end-to-end performance comparison was possible: this environment has no authorized Altare or isolated Neon access/configuration. Prior Altare evidence remains 200/200 delivered with 85 missed heartbeat deadlines and 300/300 delivered with zero misses at 125%, not three-repeat acceptance. No deployment, production cutover, or commit was made. ACC-045 remains blocked pending authorized isolated workload access and six clean Altare runs.

Deployment investigation (2026-12-25): authorized Altare SSH access is available. The running candidate's JAR checksum matches the local build associated with `08574a0`; startup logs show Flyway schema version 6 current and Spring Boot started successfully. Local and public health and readiness returned 200; OpenAPI and Swagger were reachable. The running process had been up for over ten hours, cgroup OOM-kill count was zero, and Redis authenticated PING, AOF and RDB status were healthy. The live candidate actually targets the expiring `acciora-acc045-perf` Neon child with evaluation mode enabled, contrary to the earlier deployment summary; it must not be mistaken for a production cutover. On that verified child, a four-order smoke passed with all four delivered and zero HTTP or integrity failures; login, invalid-password rejection, customer/admin authorization, cross-customer tracking rejection, and SSE snapshot plus live update were exercised. An SSE client disconnect produced broken-pipe error logging; this is a secondary observability issue, not evidence of a failed deployment. Local backend `mvnw test` passed 266 unit tests; Docker was unavailable for fresh integration verification. No current deployment failure was reproduced and no root cause for the reported failure was established. The expiring child and public evaluation endpoint remain operational risks; do not switch the candidate to production Neon without authorization or acceptance. Gemini and the full stability observation remain to be verified.

ACC-045 diagnostic-first follow-up (2026-12-25, Altare 125% CPU / 2 GiB, isolated Neon child `acciora-acc045-perf` only): timestamp-correlated simulator heartbeat timelines and 2-second backend diagnostics ranked the bottleneck as PostgreSQL connection-pool queueing during the submission-ramp peak, amplified by synchronized 100-rider heartbeat batches through the simulator's 32-wide limiter. Warm-200 evidence: Hikari pending peaked at 79–87 with ~0.9–1.0 s interval acquire means and ~1.0–1.3 s rider-ownership query means in the first 30 s, while Redis location/publish stayed ~5–20 ms, GC added only ~600–800 ms total per run, and cgroup throttling was modest in warm runs. Isolated endpoint benches passed (heartbeat 120 rps p95 479 ms; offers 160 rps p95 658 ms), eliminating either endpoint alone. Cold runs missed 84–277 deadlines concentrated in the first ~40 s (JVM/pool warm-up plus ramp); warm runs were far better. A zero-queue dispatch executor defect from `08574a0` also stalled dispatch (`TaskRejectedException`, stream plateau, warm-200 duration 383.8 s); bounding its queue to 20 (RED/GREEN `SchedulingConfigurationTest`) cut that run to ~140 s with no rejections. A dedicated rider-ownership pool was implemented, verified by IT, then reverted after three catastrophic stalls (30 s pool timeouts, Neon idle-in-transaction terminations) — total client connections above the primary pool destabilize this Neon child compute. Pool 20 halved mean order latency but worsened heartbeat tails; pool 15 was retained (`DB_POOL_MAX_SIZE` default 15), and the two `SET LOCAL` round trips in lifecycle/offer-acceptance transactions were consolidated into one `set_config` statement. Equivalent warm comparison (same simulator, isolated reset): baseline (pre-`198f333`) warm-200 missed 16 deadlines in 201.6 s (create p95 2327 ms) and warm-300 passed in 253.9 s (create p95 1150 ms); final build warm-300 passed three consecutive clean runs in 177.5–188.0 s (create p95 674–708 ms, zero missed, zero failures), and warm-200 passed five consecutive simulator runs in 126.4–136.3 s after one transient-spike failure (missed 97 in a single tick with server timers inflated; the cause was not established), with zero missed deadlines in the passes and only duplicate-offer 409 rejections (1–9) in three of them. Full local `mvnw verify` passed 267 unit and 279 integration tests with coverage gates met (Docker restored); simulator `npm test` passed 18 tests. No scenario values, deadlines, or workload intensity were changed; the simulator change only records heartbeat timelines (scheduled/started/completed/outcome). Remaining risks: cold-process first-minute heartbeat misses, rare single-tick latency spikes of unconfirmed cause, and unclassified offer-acceptance 409 responses at peak. The candidate was restored to the parent database URL with evaluation mode disabled; Render, Vercel, and production Neon were not modified, and no production cutover was performed.

ACC-045 dispatch recovery follow-up (2026-12-26): a corrected-secret 200-order run delivered 192/200, missed 25 heartbeat deadlines and had no HTTP or reported integrity failures; the other eight paid READY orders had PUBLISHED `ORDER_ACCEPTED` outbox rows but no dispatch jobs. The original notification loss mechanism is not established. Added bounded reconciliation from paid ACCEPTED/READY orders with no job or active assignment, using row locks and the existing unique job constraint. A deliberately inconsistent active-assignment fixture reproduced the missing exclusion (RED) and passed after correction; focused tests cover repeated reconciliation and a real PostgreSQL/Redis missing-notification-to-offer path. Full `mvnw verify` passed 267 unit and 283 integration tests with coverage gates. Altare candidate deployed SHA-256 `ecc5f66ef10fa5548368f8e6c7035fe53012ef7243449fb49c04baa839b6986f`; previous JAR and environment were preserved as `/opt/acciora/app.jar.acc045-pre-reconcile-20261226` and `/opt/acciora/.env.acc045-pre-reconcile-20261226`. Candidate health is UP, database target is the isolated child, Redis PING succeeds, and the running artifact contains the reconciliation method. All eight missing jobs were created automatically at 09:22:25 UTC and reached WAITING_FOR_RIDER / NO_ELIGIBLE_RIDER; zero duplicate jobs or active assignments were observed in a child-wide query. This is not evidence of completed delivery, concurrent reconciliation safety, or workload acceptance. Recovery also created hundreds of jobs for pre-existing eligible child-branch orders; retain and investigate this backlog rather than deleting or resetting data. Evaluation remains enabled on this candidate; no production cutover or Render change occurred.

Altare outbound IP geolocation was reported as Dallas, Texas, US by both IPinfo and ipapi; this does not establish why Google reported an unsupported location. Groq inference/tool calling and provider selection remain unverified. OpenRouter documents a free-only router with tool support; current Cerebras documentation says new free-trial API access requires a verified payment method and no permanently free tier is offered, incompatible with the no-card constraint. No provider was changed. Remaining gates include deployed recovery/interrupt and concurrency evidence, correlated diagnostics, heartbeat cause/remediation, and three clean repetitions of each original workload.

Additional verification: a real-PostgreSQL concurrent recovery test passed with two overlapping workers and exactly one persisted job. Full `mvnw verify` then passed 267 unit and 284 integration tests with coverage gates met. A read-only candidate query found no eligible paid ACCEPTED/READY orders without a job or active assignment, and no duplicate jobs or active assignments at inspection time. The PostgreSQL plan for the reconciliation selection used sequential scans on orders and dispatch jobs at the current child size, so its scalability and indexing remain unverified. In the failed 200-order report, the 25 missed heartbeats occurred in two synchronized batches (23 and 2); the simulator heartbeat limiter peaked at 32 active and 68 queued, but absent aligned backend metrics prevent identifying the full cause. Candidate evaluation mode remains enabled; it must be disabled or access controlled when isolated testing concludes.

Clean-environment follow-up (2026-12-26): created schema-only branch `acciora-acc045-clean-20261226` (`br-billowing-dew-bojwwo4z`) and empty database `acciora_eval`; the existing six Flyway migrations applied successfully, with the candidate using dedicated namespace `acciora:acc045-clean-20261226`. A four-order smoke delivered 4/4 with zero reported HTTP or integrity failures. An original 200-order run did not finish before the 780-second external wrapper timeout and produced no simulator report; it is incomplete, not a pass. Subsequently the Altare dashboard showed the sandbox stopped, and the backend/SSH were unreachable. A read-only database inspection found 140 delivered orders including the four smoke orders, 49 PLACED/unpaid orders, zero active assignments and zero eligible paid orders missing jobs; those figures do not establish how many orders the simulator submitted or received responses for. The sandbox was started again on the same isolated target; its stopping cause remains unknown. Timestamped diagnostics recorded 66 connection-acquisition timeout warnings, a full 15-connection Hikari pool and up to 79 waiters in one warning. Sanitized evidence is retained outside Git under `acc045-clean-mandatory-1-backend-diagnostics.log`. An EXPLAIN ANALYZE of the read-only reconciliation selection on the small quiescent test dataset used the order status index and completed in 0.137 ms; it is not a representative loaded-scale measurement. Prevented automatic expiration of the older child branch to preserve its data.

The simulator's post-workload final rider checks were serial, so a stopped backend could delay the report by 100 request timeouts. A regression failed with only one concurrent check; the implementation now uses the existing bounded polling limiter without reducing checks or changing workload thresholds, and all 22 simulator tests pass. The updated local Groq key successfully listed models from both the local machine and Altare with an identifying User-Agent. A separate default-User-Agent request received Cloudflare HTTP 403 with plaintext `error code: 1010`, not a provider JSON authentication error; this does not explain every historical 403. No inference was attempted because the key's organization billing tier could not be established and the owner requires free-only operation. No provider configuration or credentials were changed. Live inference/tool calling, recovery through actual offers, heartbeat remediation, and all six new clean acceptance repetitions remain incomplete.

Subsequently the owner confirmed that the Groq organization is on the Free plan and authorized minimal inference. `openai/gpt-oss-20b` returned a minimal response locally and from Altare, but not yet through the application. Local Spring AI configuration now supports selecting an OpenAI-compatible provider while retaining Google; a provider integration test exercises model selection and a simulated tool-calling exchange. The latest Failsafe report records 286 integration tests with zero failures or errors, including both provider tests. This is not live Groq tool-calling or deployed verification; no Groq configuration has been deployed. ACC-045 remains blocked on the outstanding recovery, performance, security and acceptance gates above.

ACC-045 Groq live verification follow-up (2026-12-26): direct Groq checks with the Free-plan key returned model listing (`openai/gpt-oss-20b` present), a plain completion, and a raw two-step tool-calling exchange; response headers exposed the observed free-tier buckets for this model (100 requests and 8,000 tokens per minute window). The first genuine Acciora support-API run failed closed correctly: Groq returned HTTP 400 (`reasoning_content` unsupported on the replayed assistant tool-call message) and the API returned the explicitly labeled deterministic fallback with zero tools used, so fallback was not counted as AI execution. A deterministic stub reproduced the replay defect (RED), and the fix sets Spring AI `spring.ai.openai.chat.replay-reasoning-content=false` (overridable via `AI_REPLAY_REASONING_CONTENT`) for the OpenAI-compatible provider; the stub now asserts reasoning is never replayed. Google GenAI configuration is retained unchanged. A gated live integration test (`GroqLiveSupportIT`, skipped unless `ACCIORA_GROQ_LIVE=true`) then passed locally for status/payment and delay questions with source `AI_TOOL_CALLING`, actually executed tools (`getOrderDetails`, `getPaymentStatus`, `getDelayClassification`) against the test database, grounded facts, and deterministic fallback/unauthorized-concealment coverage retained. Full `mvnw verify` passed 267 unit and 289 integration tests (2 live tests skipped) with coverage gates met.

ACC-045 deployment and dispatch follow-up (2026-12-26): deployed JAR SHA-256 `eeaa4f3fe5484df9e40bef006a48cc6a841b2becfaa7bd7aa36feb8d391d72d9`, then offer-fix JAR SHA-256 `66221802dcd01fd8b235486f315f5ef7029236ddab60baceb9f3abf634ac921e`, to the isolated Altare candidate on the clean branch with namespace `acciora:acc045-clean-20261226`; prior JAR/.env pairs preserved as `.acc045-pre-groq-20261226` and `.acc045-pre-offerfix-20261226`. The Groq key was transferred over SSH via a short-lived mode-0600 file and never printed or committed; process environ confirms provider `openai`, model `openai/gpt-oss-20b`, Groq base URL, and health UP. Deployed support verification passed before and after a sandbox restart: both questions returned `AI_TOOL_CALLING` with executed tools and grounded facts, and another customer's order was concealed with 404. Deployed smoke delivered 4/4 through offer, acceptance, pickup and delivery (post-restart smoke was starved by stopped-run backlog competing for two riders; the 100-rider workloads were not). Read-only clean-branch checks found zero eligible paid orders missing jobs, zero duplicate jobs and zero active assignments. Offer-expiry forensics showed six offers created within one second for a single nearest rider (pending offers do not consume capacity) expiring unaccepted at peak queueing; TDD (RED/GREEN `DispatchAssignmentIT` plus the dispatch suite, 39 tests) added a guard excluding riders with an unexpired pending offer from new candidacy, rechecked inside the offer transaction. Acceptance still revalidates capacity under locks and the 30-second offer TTL is unchanged. No production cutover occurred.

Altare-primary preparation (2026-12-27 IST): `DISPATCH_ENABLED` now gates the outbox publisher, stream consumer, recovery scheduler and offer-expiration scheduler (default on), so a standby sharing the production database cannot consume dispatch work. The Altare recovery launcher accepts `--expected-database` (default `acciora_bench`). Merged `main` `6be1d72` was built from a clean archive (embedded `git.revision`, JAR SHA-256 `66bfe279f27caea6e366bcf5839552fefb5c6011635f985ca1fb92fe8e2a6de2`), deployed to Altare with the previous JAR preserved as `app-rollback-e7df9737-before-66bfe279.jar`, and the schedule now runs recovery v4 with the new checksum. On the isolated bench database: actor provisioning returned 200 in 16.881s (within the original 20s timeout) via a temporary loopback-only eval window; one complete order delivered with SSE snapshot/updates/ETA and genuine Groq `AI_TOOL_CALLING`; the controlled 100-order workload delivered 100/100 with zero HTTP failures (19,732 requests) and zero integrity violations, 5/5 SSE observers successful, but 293 missed heartbeat deadlines (strict simulator gate failed; internal ≥96/100 + zero-integrity criteria met). Read-only bench reconciliation confirmed exactly those 100 orders DELIVERED/PAID with no duplicate active assignments or counter mismatches. An inactive production candidate env (`.env.production-candidate`, submission database, `DISPATCH_ENABLED=true`, namespace `acciora:altare-prod`) is staged on Altare. Production Vercel routing still targets Render; cutover and rollback steps are documented in `deployment/altare/README.md` and require explicit owner authorization. Official 200/300-order acceptance remains separate and unverified for this release.

Production cutover executed (2026-12-27 IST, owner-authorized): pre-switch checks passed (Altare readiness/revision `6be1d72`; `acciora_submission` Flyway v6 with 9 delivered orders, no pending offers/jobs, no duplicate assignments or counter mismatches; JWT signature compatibility verified cross-backend). Render was upgraded to `581c081` and set `DISPATCH_ENABLED=false` (redeployed), so only Altare processes dispatch for the shared database. A handoff order created, paid and marked READY on Render produced no offer while Render workers were off; after Altare swapped to the staged production env (recovery v4, `--expected-database acciora_submission`, namespace `acciora:altare-prod`), Altare dispatched, accepted, picked up and delivered it with SSE/ETA and a genuine Groq tool call, releasing rider capacity. The recovery schedule now expects the production database/host/namespace and JAR `66bfe279…`. Vercel Production `VITE_API_BASE_URL` was recreated as a Config variable pointing to `https://acciora-api.go.altare.global` (the previous Secret-typed variable rejected edits); Render remains deployed and reachable as rollback. During staging, an unquoted `&channel_binding=require` in the Neon URL initially hid `DATABASE_URL` from bash sourcing; quoting the value fixed recovery. Rollback remains: disable Altare dispatch, re-enable Render (`DISPATCH_ENABLED=true` + redeploy), repoint Vercel to Render, redeploy. No production data was deleted or reset; official 200/300-order acceptance remains unverified.

ACC-045 infrastructure diagnosis (2026-12-26): the saturated pool is the PostgreSQL Hikari pool (15/15 active, up to 54–87 pending across runs, acquisition waits to the 30-second timeout in the cold clean-branch run; Redis is co-located and its timers stayed comparatively small, and HTTP threads queue on database acquisition). Rider heartbeats hold a connection only for one existence query outside any Redis transaction, so queueing sits behind longer order/offer transactions spanning multiple remote Neon round trips under the 1.25-core cgroup throttle (134.8s cumulative throttled time in one 150s window, GC growth only ~1.4s, heap ~1.2GiB of 2GiB). First mandatory runs after a restart miss 40–51 heartbeat deadlines concentrated in the first 40s (JVM/pool warm-up, Neon compute waking from 0.25 CU, synchronized heartbeat batches through the 32-wide simulator limiter); warm runs miss zero. The clean branch compute was temporarily fixed at 2 CU during runs to remove autoscale lag and reverted to 0.25↔2 CU afterwards. The Altare sandbox stopped at platform level three times under sustained load (SSH refused, no JVM-exit supervisor log, host load average 130–200 on us-dal02); the supervisor does not autostart on sandbox boot and was relaunched manually, recovering health each time. No application crash evidence was found; the stop cause remains platform-side and unconfirmed.

ACC-045 final workload evidence on the deployed offer-fix build (2026-12-26, unchanged simulator presets, no resets or data deletion): mandatory 200 at 10/s — first cold run failed with 51 missed deadlines (200/200 delivered, 149.7s), then three consecutive clean passes in 95.6s, 93.3s and 98.5s (200/200 delivered, zero missed deadlines, zero HTTP failures, zero integrity violations, create p95 ≈1.43–1.45s, heartbeat p95 ≈1.06–1.24s). Evaluation 300 at 2.5/s — clean passes of 137.8s (create p95 674ms), 143.5s (686ms) and post-restart 293.0s (1177ms), i.e. three clean repetitions on the final build; intervening attempts failed from a simulator-side ~7s spike with clean backend diagnostics (100 missed in one tick) and sandbox stops invalidating two runs. Before the offer fix, mandatory runs on the Groq build had 1–6 offer-expiry 409s per run; after the fix every counted pass accepted 200/200 offers first-try with zero rejections. A fresh live-frontend browser check confirmed the login page renders without console errors or horizontal overflow and dark→light theme switching persists; no frontend code changed. Candidate evaluation mode was then disabled (`EVAL_ENABLED=false`, healthy restart, `/api/eval/actors` returns 404 unauthenticated) while Groq configuration was retained; evaluator access remains available by setting `EVAL_ENABLED=true` in the evaluator's own deployment. Render, Vercel and production Neon were not modified. Residual risks: cold-start first-minute heartbeat misses after a backend restart, Altare host instability on us-dal02, and Neon autoscale lag on an idle branch.

Scope:

- Deployed smoke tests.
- Deployed evaluator workload.
- Final integrity verification.
- README completion.
- Architecture walkthrough.
- Concurrency explanation.
- Known limitation documentation.
- Repository visibility verification.

Acceptance:

- Mandatory deployed workflows pass.
- Required evaluator endpoints are accessible.
- Zero integrity violations are observed.
- Genuine AI tool calling is demonstrated.
- Repository is publicly accessible when required.
- Submission instructions are complete.

Milestone gate: Mandatory project submission ready.

---

## 19. Optional Bonus Requirements

Begin only after mandatory correctness is established.

### ACC-046 — Route-Compatible Order Batching

Priority: P1
Dependencies: ACC-023, ACC-036
Status: TODO

Scope:

- Identify route-compatible orders.
- Respect rider capacity.
- Rank compatible delivery combinations.
- Preserve assignment uniqueness.
- Verify batching under contention.

Acceptance:

- Two compatible orders can share a rider.
- Capacity is never exceeded.
- Route compatibility is measurable.
- Mandatory dispatch behavior remains correct.

### ACC-047 — Surge-Aware Dispatch

Priority: P1
Dependencies: ACC-020, ACC-036
Status: TODO

Scope:

- Detect demand and supply imbalance.
- Introduce deterministic surge-aware ranking.
- Preserve eligibility constraints.
- Measure impact through simulator.

Acceptance:

- Ranking responds to actual operational demand.
- No ineligible rider receives an assignment.
- Mandatory dispatch behavior remains compatible.

### ACC-048 — Rate Limiting

Priority: P1
Dependencies: ACC-007, ACC-036
Status: TODO

Scope:

- Authentication request limits.
- AI request limits.
- Actor-aware API limits.
- Appropriate HTTP 429 responses.

Acceptance:

- Abusive traffic is restricted.
- Normal five-second location updates remain functional.
- Evaluation workloads are not incorrectly throttled.

### ACC-049 — Enhanced Operational Visualization

Priority: P2
Dependencies: ACC-042
Status: TODO

Scope:

- Dispatch backlog visualization.
- Rider utilization.
- Delay distribution.
- Actual operational charts.

Acceptance:

- Visualizations use real data.
- Mandatory workflows remain unaffected.

Optional tasks must be explicitly marked DEFERRED if time is insufficient.

---

## 20. Master Task Register

This register is the authoritative status summary.

Update it together with the current execution pointer.

| Task | Description | Priority | Status |
|---|---|---|---|
| ACC-001 | Environment verification | P0 | VERIFIED |
| ACC-002 | Backend initialization | P0 | VERIFIED |
| ACC-003 | Infrastructure and quality | P0 | VERIFIED |
| ACC-004 | Actor persistence | P0 | VERIFIED |
| ACC-005 | Registration and login | P0 | VERIFIED |
| ACC-006 | Authorization | P0 | VERIFIED |
| ACC-007 | Validation and errors | P0 | VERIFIED |
| ACC-008 | Order persistence | P0 | VERIFIED |
| ACC-009 | Idempotent creation | P0 | VERIFIED |
| ACC-010 | Order retrieval | P0 | VERIFIED |
| ACC-011 | Order lifecycle | P0 | VERIFIED |
| ACC-012 | Webhook signatures | P0 | VERIFIED |
| ACC-013 | Payment processing | P0 | VERIFIED |
| ACC-014 | Redis location | P0 | VERIFIED |
| ACC-015 | Rider APIs | P0 | VERIFIED |
| ACC-016 | Offline detection | P0 | VERIFIED |
| ACC-017 | Dispatch persistence | P0 | VERIFIED |
| ACC-018 | Stream messaging | P0 | VERIFIED |
| ACC-019 | Dispatch workers | P0 | VERIFIED |
| ACC-020 | Candidate selection | P0 | VERIFIED |
| ACC-021 | Offer expiration | P0 | VERIFIED |
| ACC-022 | Offer acceptance | P0 | VERIFIED |
| ACC-023 | Assignment lifecycle | P0 | VERIFIED |
| ACC-024 | Tracking events | P0 | VERIFIED |
| ACC-025 | SSE tracking | P0 | VERIFIED |
| ACC-026 | ETA calculation | P0 | VERIFIED |
| ACC-027 | Tracking reliability | P0 | VERIFIED |
| ACC-028 | Delay classification | P0 | VERIFIED |
| ACC-029 | AI tools | P0 | VERIFIED |
| ACC-030 | Spring AI integration | P0 | DONE (live provider tool calling verified) |
| ACC-031 | Operations APIs | P0 | DONE |
| ACC-032 | Evaluation actors | P0 | DONE |
| ACC-033 | Concurrency verification | P0 | DONE |
| ACC-034 | Mandatory simulator | P0 | DONE |
| ACC-035 | Evaluation workload | P0 | DONE |
| ACC-036 | Backend acceptance | P0 | VERIFIED (local and remote CI) |
| ACC-037 | Frontend foundation | P0 | DONE |
| ACC-038 | Customer and restaurant | P0 | VERIFIED (local and remote CI) |
| ACC-039 | Rider interface | P0 | DONE |
| ACC-040 | Tracking interface | P0 | DONE |
| ACC-041 | AI and administration | P0 | DONE |
| ACC-042 | Frontend acceptance | P0 | DONE |
| ACC-043 | Deployment preparation | P0 | VERIFIED (B-004 hosting behavior unverified) |
| ACC-044 | Live deployment | P0 | DONE (Redis free-tier durability tracked as B-004) |
| ACC-045 | Final evaluation | P0 | BLOCKED (dispatch eligibility review, controlled recovery, clean workload acceptance, and image publishing remain unresolved) |
| ACC-046 | Order batching | P1 | TODO |
| ACC-047 | Surge-aware dispatch | P1 | TODO |
| ACC-048 | Rate limiting | P1 | TODO |
| ACC-049 | Operational visualization | P2 | TODO |

Do not maintain a second independent task register elsewhere.

Task descriptions establish scope; this table establishes current status.

---

## 21. Requirement-Level Git Workflow

Each completed task or coherent requirement group should produce one meaningful commit.

A task may contain multiple test-writing and implementation iterations.

Do not commit after each RED, GREEN, or REFACTOR stage.

Example:

```text
ACC-022: Atomic Offer Acceptance

RED:
  Write tests for valid acceptance.
  Write tests for duplicate acceptance.
  Write tests for expired acceptance.
  Write tests for capacity contention.

GREEN:
  Implement transactional acceptance.
  Implement locking and constraints.
  Resolve failing scenarios.

REFACTOR:
  Improve service boundaries.
  Remove duplicated validation.
  Preserve transaction correctness.

VERIFY:
  Run unit tests.
  Run integration tests.
  Run concurrency tests.
  Run relevant regression checks.

COMMIT:
  feat(dispatch): enforce atomic rider offer acceptance

PUSH:
  Push the verified requirement.
```

Related tasks may share one commit when they form an inseparable verified requirement.

Do not combine unrelated features into a large unreviewable commit.

---

## 22. Progress Evidence

Maintain concise records for completed requirements.

Template:

```text
Task: ACC-XXX
Status: VERIFIED / DONE
Implementation: Short description
TDD: RED confirmed; GREEN passed; refactor verified
Tests: Actual passed/failed/skipped counts
Integration: Actual result or N/A
Concurrency: Actual result or N/A
Coverage: Actual measurement when applicable
Commit: Confirmed SHA when available
Push/CI: Actual result
Outstanding issues: None or specific issue
```

Do not paste complete test logs into this document.

Keep generated test reports as build artifacts.

For older completed tasks, retain concise evidence rather than expanding PLAN.md indefinitely.

Do not create separate daily progress documents.

### Completed Task Evidence

```text
Task: ACC-001
Status: VERIFIED
Implementation: Toolchain and backend dependency gate verified.
TDD: N/A (environment verification)
Tests: N/A
Integration: Docker hello-world executed successfully
Concurrency: N/A
Coverage: N/A
Commit: fc89bcf (environment checkpoint)
Push/CI: Pushed; CI not configured yet
Outstanding issues: Frontend dependency gate deferred to ACC-037; AI availability tracked as B-003
```

```text
Task: ACC-037
Status: VERIFIED
Implementation: React/TypeScript/Vite/Tailwind foundation with themes, memory-only auth, protected role routing and shared layout.
TDD: Tests written with each foundation module; import and accessible-name defects corrected from RED runs
Tests: Frontend 16 passed; coverage 95% lines, 84.4% branches; production build passed
Integration: Live register/login/me through the Vite proxy against the real backend; unauthenticated me returned 401
Concurrency: N/A (single-page client foundation)
Coverage: 95% lines (minimum 75%)
Dependencies: React 19.3.1, TypeScript 5.9.3, Vite 8.4.5, Tailwind 4.3.5, React Router 7.18.8, Vitest 4.1.12; lockfile committed
Commit: Recorded in git log (ACC-037 checkpoint)
Push/CI: Pushed to origin/main; backend CI does not build the frontend
Outstanding issues: Remaining role workflows (ACC-038 to ACC-042); ACC-030-B/B-003 open
```

```text
Task: ACC-038
Status: VERIFIED
Implementation: Customer discovery, order entry/history/details/cancellation and restaurant order management with legal lifecycle actions.
TDD: 16 workflow tests and 3 regression tests; three real defects (route guards, late-401 session clearing, cross-role saved destination) fixed with tests
Tests: Frontend 32 passed; coverage 93.98% lines, 86.66% branches; production build passed
Integration: Live browser flow through Vite against an isolated real backend stack; fixtures removed afterwards
Concurrency: N/A (browser workflows); double-submission prevented and idempotent retry identity verified
Coverage: 93.98% lines (minimum 75%)
Dependencies: No new frontend packages
Commit: Recorded in git log (ACC-038 checkpoint)
Push/CI: Pushed to origin/main; the new frontend CI job verifies coverage and build
Outstanding issues: Rider/admin/support/tracking UI (ACC-039 to ACC-042); ACC-030-B/B-003 open
```

```text
Task: ACC-039
Status: VERIFIED
Implementation: Rider dashboard, availability, labeled location sharing, offer polling/countdown/acceptance and independent assignment actions.
TDD: 12 rider tests; TypeScript and behavior defects corrected from RED runs
Tests: Frontend 44 passed; coverage 91.82% lines, 84.69% branches; production build passed
Integration: Component tests use exact backend response shapes; rider endpoints verified by backend integration tests (no live browser run for this task)
Concurrency: In-flight location requests never overlap; 5s interval and stop behavior tested in isolation
Coverage: 91.82% lines (minimum 75%)
Dependencies: No new frontend packages
Commit: Recorded in git log (ACC-039 checkpoint)
Push/CI: Pushed to origin/main; frontend and backend CI jobs
Outstanding issues: Tracking, admin and support UI (ACC-040 to ACC-042); ACC-030-B/B-003 open
```

```text
Task: ACC-040
Status: VERIFIED
Implementation: Authenticated fetch-based SSE tracking with reconciliation, map, timeline, ETA, connection and staleness indicators.
TDD: 23 tracking tests; three real stream defects (terminal stop, retryable reconnect, authorization retry loop) found and fixed
Tests: Frontend 67 passed; coverage 91.62% lines, 83.94% branches; production build passed
Integration: Component/page tests use the documented SSE event contract; backend tracking ITs cover the server stream
Concurrency: Forward-only order versions and location sequences; bounded reconnect backoff; no reconnect after terminal
Coverage: 91.62% lines (minimum 75%)
Dependencies: Leaflet 1.9.4, React Leaflet 5.0.0, @types/leaflet 1.9.23 (approved stack)
Commit: Recorded in git log (ACC-040 checkpoint)
Push/CI: Pushed to origin/main; frontend and backend CI jobs
Outstanding issues: Admin and support UI (ACC-041, ACC-042); ACC-030-B/B-003 open
```

```text
Task: ACC-041
Status: VERIFIED
Implementation: Customer/admin AI support interface, operational overview, filtered orders and delay analysis.
TDD: 11 new support/admin tests; query-scoping and exact-text defects corrected from RED runs
Tests: Frontend 78 passed; coverage 92.01% lines, 85.14% branches; production build passed
Integration: Component tests use exact backend contracts; endpoints covered by SupportToolsIT, SupportApiIT and OperationsApiIT (no live AI)
Concurrency: N/A (read-mostly dashboards); duplicate support submission prevented
Coverage: 92.01% lines (minimum 75%)
Dependencies: No new packages
Commit: Recorded in git log (ACC-041 checkpoint)
Push/CI: Pushed to origin/main; frontend and backend CI jobs
Outstanding issues: ACC-042 quality/E2E verification; ACC-030-B/B-003 open
```

```text
Task: ACC-042
Status: VERIFIED
Implementation: ESLint with TypeScript, React Hooks and jsx-a11y; lint/typecheck scripts; React defects fixed.
TDD: Lint findings drove three production fixes (render-time ref writes, effect state reset)
Tests: Frontend 78 passed; coverage 92.01% lines, 85.23% branches; TypeScript and production build passed
Integration: Live browser workflow (login, discovery, order creation, details, SSE tracking, theme toggle, support fallback)
Concurrency: N/A (verification task)
Coverage: 92.01% lines (minimum 75%)
Dependencies: ESLint 9 and plugins (ESLint 10 unsupported by jsx-a11y)
Commit: Recorded in git log (ACC-042 checkpoint)
Push/CI: Pushed to origin/main; frontend CI now runs coverage, lint and build
Outstanding issues: No automated Playwright E2E suite or mobile-viewport verification; deployment ACC-043 next
```

```text
Task: ACC-030-B (live AI verification)
Status: VERIFIED
Implementation: Real Gemini provider invocation through the existing support gateway and authorized tool adapter.
Fix: @ConditionalOnBean replaced by ObjectProvider<ChatModel> (auto-configuration ordering made the gateway absent).
Tests: Full backend verify passed after the fix (245 unit/MockMvc, 251 integration).
Live evidence: source=AI_TOOL_CALLING; tools used getOrderDetails, getRiderTracking, getDeliveryEstimate; facts matched a real PLACED/PENDING order.
Configuration: AI_MODEL_PROVIDER=google-genai, model gemini-3.5-flash-lite (gemini-2.5-flash is no longer available to new users).
Commit: Recorded in git log (support gateway fix)
Push/CI: Pushed to origin/main; CI verifies the backend suite (live calls are not part of CI).
Outstanding issues: Deployed AI verification remains ACC-044; no live call is made in CI.
```

```text
Task: ACC-002
Status: VERIFIED
Implementation: Spring Boot 4.1.4 backend with Maven Wrapper, local profile and actuator health endpoint.
TDD: Scaffold context-load test passes
Tests: 1 passed, 0 failed
Integration: Application started; /actuator/health returned UP
Concurrency: N/A
Coverage: N/A (configured in ACC-003)
Commit: Recorded in git log (ACC-002 checkpoint)
Push/CI: Pushed to origin/main; CI not configured yet
Outstanding issues: None
```

```text
Task: ACC-003
Status: VERIFIED
Implementation: Docker Compose infrastructure, Flyway/JPA persistence baseline, Testcontainers integration testing, JaCoCo gate, Surefire/Failsafe split and GitHub Actions backend workflow.
TDD: Integration-test-first for database wiring; failures investigated and corrected (Testcontainers 2.x coordinates, Flyway starter module, UTC timezone)
Tests: Surefire 0; Failsafe 2 passed, 0 failed
Integration: Real PostgreSQL 17.12 via Testcontainers; Flyway created schema history; Redis 8.2 healthy via Compose
Concurrency: N/A
Coverage: JaCoCo check passed (90% line / 85% branch thresholds configured)
Commit: Recorded in git log (ACC-003 checkpoint)
Push/CI: Pushed to origin/main; GitHub Actions workflow added, first remote run pending
Outstanding issues: Redis Testcontainers wiring deferred to ACC-014; CI result not yet observed
```

```text
Task: ACC-004
Status: VERIFIED
Implementation: JPA entities, repositories and V1 schema for users, customers, restaurants and riders.
TDD: RED confirmed (schema validation: missing table [customers]); GREEN with migration; REFACTOR reviewed
Tests: Unit 10 passed; Integration 7 passed
Integration: Real PostgreSQL 17 via Testcontainers
Concurrency: N/A
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-004 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: None
```

```text
Task: ACC-005
Status: VERIFIED
Implementation: Customer registration, Argon2id hashing, login with JWT issuance, current-user endpoint and stateless resource-server security.
TDD: RED confirmed (missing JwtDecoder and endpoints); GREEN with implementation; REFACTOR removed redundant httpBasic
Tests: Unit 10 passed; Integration 9 passed (AuthApiIT)
Integration: Real PostgreSQL 17 via Testcontainers; MockMvc through full security filter chain
Concurrency: N/A
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-005 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: None
```

```text
Task: ACC-006
Status: VERIFIED
Implementation: Issuer-validated JWT decoding, method security, structured 401/403 error handling.
TDD: RED confirmed (3 failures: issuer accepted, role not enforced, no JSON error body); GREEN after implementation
Tests: Unit 10 passed; Integration 17 passed (AuthApiIT)
Integration: Real PostgreSQL 17 via Testcontainers; MockMvc through full security filter chain
Concurrency: N/A
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-006 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: TOKEN_EXPIRED detection relies on decoder error message text; revisit with structured error work in ACC-007
```

```text
Task: ACC-007
Status: VERIFIED
Implementation: Global exception handler, request correlation filter, unified error contract and OpenAPI configuration.
TDD: RED confirmed (6 failures, 1 error in ErrorHandlingIT); GREEN after implementation
Tests: Unit 10 passed; Integration 31 passed (7 in ErrorHandlingIT)
Integration: Real PostgreSQL 17 via Testcontainers; MockMvc through full stack
Concurrency: N/A
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-007 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: None
```

```text
Task: ACC-008
Status: VERIFIED
Implementation: Restaurant discovery API, Order and OrderStatusHistory persistence with V2 schema.
TDD: RED confirmed (schema validation: missing table [order_status_history]); GREEN after implementation
Tests: Unit 14 passed; Integration 45 passed (5 OrderPersistenceIT, 7 RestaurantApiIT)
Integration: Real PostgreSQL 17 via Testcontainers
Concurrency: N/A
Coverage: JaCoCo check passed after adding branch-focused tests
Commit: Recorded in git log (ACC-008 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: None
```

```text
Task: ACC-009
Status: VERIFIED
Implementation: Idempotent order creation endpoint with durable PostgreSQL-backed key claiming and original-response replay.
TDD: RED confirmed (missing idempotency schema); GREEN after V3 migration; concurrency scenarios executed
Tests: Unit 15 passed; Integration 55 passed (8 OrderApiIT, 2 OrderCreationConcurrencyIT)
Integration: Real PostgreSQL 17 via Testcontainers; real concurrent transactions for race scenarios
Concurrency: Concurrent equivalent requests produced one order; conflicting requests produced one order plus 409
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-009 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: None
```

```text
Task: ACC-010
Status: VERIFIED
Implementation: Role-scoped order retrieval and listing with ownership enforcement.
TDD: RED confirmed (7 of 9 retrieval tests failed before implementation); GREEN after implementation
Tests: Unit 15 passed; Integration 64 passed (9 OrderRetrievalIT)
Integration: Real PostgreSQL 17 via Testcontainers; MockMvc through full security chain
Concurrency: N/A
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-010 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: Rider order visibility awaits assignment support in dispatch milestones
```

```text
Task: ACC-012 (completed with ACC-013 checkpoint)
Status: VERIFIED
Implementation: Raw-byte HMAC-SHA256 webhook verification with strict header and timestamp validation.
TDD: RED confirmed (13 of 36 verifier cases failed); GREEN after JCA implementation
Tests: 36 verifier cases; 4 standalone MockMvc cases; 1 configuration validation test
Integration: Production webhook route integrated and exercised in PaymentWebhookIT
Concurrency: N/A for signature verification
Coverage: JaCoCo check passed
Commit: 58b3016 (verifier checkpoint); integration in ACC-013 checkpoint
Push/CI: 58b3016 pushed; CI passed
Outstanding issues: None
```

```text
Task: ACC-013
Status: VERIFIED
Implementation: Durable webhook processing with event deduplication, amount validation, atomic payment effects and late-payment policy.
TDD: RED confirmed (11 of 11 webhook tests failed before the route existed); GREEN with corrections to two incorrect test expectations
Tests: Integration 92 passed (11 PaymentWebhookIT, 1 PaymentWebhookConcurrencyIT); Unit 201 passed overall
Integration: Real PostgreSQL 17 via Testcontainers with real concurrent transactions
Concurrency: Concurrent duplicate delivery produced one payment, one event and one business effect
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-013 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: None for M6 scope; real payment gateways and refunds remain out of scope
```

```text
Task: ACC-014
Status: VERIFIED
Implementation: Atomic Redis GEO location store with metadata, sequence, freshness and namespace handling.
TDD: RED confirmed (9 errors: no store bean); GREEN after Lua-backed implementation
Tests: Integration 102 passed (10 RiderLocationStoreIT); Unit 201 passed overall
Integration: Real Redis 8.2 and PostgreSQL 17 via Testcontainers
Concurrency: Atomic multi-key update via server-side Lua script
Coverage: JaCoCo check passed after adding validation-path tests
Commit: Recorded in git log (ACC-014 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: Stale GEO cleanup is implemented with ACC-016
```

```text
Task: ACC-015
Status: VERIFIED
Implementation: Rider location, profile and availability endpoints with ownership enforcement.
TDD: RED confirmed (7 of 7 rider API tests failed before the endpoints existed); GREEN after implementation
Tests: Integration 110 passed (7 RiderApiIT, 1 RiderLocationFailureIT); Unit 201 passed overall
Integration: Real PostgreSQL 17 and Redis 8.2 via Testcontainers
Concurrency: N/A for these endpoints
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-015 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: Numeric strings are coerced by Jackson (documented default); stale GEO cleanup is ACC-016
```

```text
Task: ACC-016
Status: VERIFIED
Implementation: Freshness-based offline exclusion, atomic stale GEO cleanup and candidate eligibility.
TDD: RED confirmed (cleanup stub and unfiltered candidate stub failed); GREEN after Lua cleanup and eligibility filtering
Tests: Integration 115 passed (12 RiderLocationStoreIT, 4 RiderEligibilityIT); Unit 201 passed overall
Integration: Real Redis 8.2 and PostgreSQL 17 via Testcontainers
Concurrency: Cleanup rechecks latest accepted update atomically before removing a member
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-016 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: None
```

```text
Task: ACC-017
Status: VERIFIED
Implementation: Dispatch job, offer and assignment persistence with transactional outbox records.
TDD: RED confirmed (schema validation: missing table [dispatch_jobs]); GREEN after V6 migration
Tests: Integration 123 passed (6 DispatchPersistenceIT, 2 DispatchOutboxIT); Unit 201 passed overall
Integration: Real PostgreSQL 17 via Testcontainers with committed and rolled-back transactions
Concurrency: Database partial unique indexes protect assignment and offer uniqueness
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-017 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: Outbox publishing and workers remain ACC-018/019
```

```text
Task: ACC-018
Status: VERIFIED
Implementation: Transactional outbox publisher and Redis Streams consumer with group, ack and pending recovery.
TDD: Tests developed with the plumbing; failures corrected (BUSYGROUP cause chain, XCLAIM signature, duplicate-delivery expectation)
Tests: Unit 208 passed overall (3 OutboxPublisherTest, 1 DispatchStreamConsumerTest); Integration 136 passed (4 OutboxPublisherIT, 4 DispatchStreamConsumerIT)
Integration: Real Redis 8.2 and PostgreSQL 17 via Testcontainers
Concurrency: At-least-once delivery verified; idempotent handler produced one effect for duplicate delivery
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-018 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: Production dispatch handler remains ACC-019/020
```

```text
Task: ACC-019
Status: VERIFIED
Implementation: Durable dispatch worker with leased job claims, bounded retry backoff and lease recovery scheduler.
TDD: RED confirmed (stale-entity and backoff assertions failed); GREEN after JDBC state reads and fixes
Tests: Unit 210 passed overall; Integration 143 passed (5 DispatchJobStoreIT, 3 DispatchWorkerIT)
Integration: Real PostgreSQL 17 via Testcontainers
Concurrency: Atomic claim verified; stale-worker release rejected after lease reclaim
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-019 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: Rider selection and offer creation remain ACC-020
```

```text
Task: ACC-020
Status: VERIFIED
Implementation: Deterministic candidate selection, offer creation, order-accepted job creation and no-candidate retry.
TDD: RED confirmed (routing, staleness and geometry failures reproduced); GREEN after corrections
Tests: Unit 210 passed overall; Integration 150 passed (5 DispatchAssignmentIT, 4 DispatchWorkerIT, 5 RiderEligibilityIT)
Integration: Real PostgreSQL 17 and Redis 8.2 via Testcontainers
Concurrency: Claim serialization plus partial unique pending-offer index
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-020 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: Offer retrieval/expiration remains ACC-021
```

```text
Task: ACC-021
Status: VERIFIED
Implementation: Owner-scoped actionable offer retrieval and duplicate-safe offer expiration with redispatch signalling.
TDD: RED confirmed (3 failures in each new IT); GREEN after implementation
Tests: Unit 210 passed overall; Integration 159 passed (5 OfferApiIT, 4 OfferExpirationIT)
Integration: Real PostgreSQL 17 and Redis 8.2 via Testcontainers
Concurrency: Conditional updates under FOR UPDATE SKIP LOCKED prevent duplicate expiration effects
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-021 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: None
```

```text
Task: ACC-022
Status: VERIFIED
Implementation: Atomic offer acceptance with canonical lock ordering, fresh expiration validation and capacity consumption.
TDD: RED confirmed (12 failures across the two new ITs); GREEN after the projection fix and test corrections
Tests: Unit 210 passed overall; Integration 172 passed (10 OfferAcceptanceIT, 3 OfferAcceptanceConcurrencyIT)
Integration: Real PostgreSQL 17 via Testcontainers with real concurrent transactions
Concurrency: Duplicate accepts produced one assignment; capacity contention produced one success and one conflict; late acceptance after lock wait rejected
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-022 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: Assignment lifecycle and capacity release remain ACC-023
```

```text
Task: ACC-023
Status: VERIFIED
Implementation: Rider pickup/delivery, atomic assignment termination and capacity release, assignment retrieval.
TDD: RED confirmed (endpoint behaviors failed before wiring); GREEN after port/coordinator integration
Tests: Unit 213 passed overall; Integration 183 passed (5 OrderLifecycleRiderIT, 4 RiderAssignmentApiIT)
Integration: Real PostgreSQL 17 via Testcontainers
Concurrency: Capacity released exactly once through ACTIVE-only termination under rider row lock
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-023 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: Outstanding-offer invalidation on cancellation remains open
```

```text
Task: ACC-024
Status: VERIFIED
Implementation: Tracking Pub/Sub fan-out for committed order events and authoritative rider location notifications.
TDD: RED confirmed (ORDER_ACCEPTED never reached tracking); GREEN after multi-destination fan-out
Tests: Unit 213 passed overall; Integration 186 passed (3 TrackingEventIT)
Integration: Real Redis 8.2 Pub/Sub subscriber with real PostgreSQL 17 fixtures via Testcontainers
Concurrency: N/A
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-024 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: None
```

```text
Task: ACC-025
Status: VERIFIED
Implementation: Authenticated SSE order tracking with snapshots, live Pub/Sub updates, heartbeats, cleanup and terminal stop.
TDD: RED confirmed (missing endpoints and tracking wiring); GREEN after implementation
Tests: Unit 213 passed overall; Integration 198 passed (10 OrderTrackingIT)
Integration: Real PostgreSQL 17 and Redis 8.2 via Testcontainers
Concurrency: Shared subscription registry; snapshot rebuilds make duplicate notifications harmless
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-025 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: ETA fields remain null until ACC-026
```

```text
Task: ACC-026
Status: VERIFIED
Implementation: Deterministic stage-aware ETA with Haversine distance, road approximation and availability metadata.
TDD: RED confirmed (compilation of calculator tests failed against missing implementation); GREEN after implementation
Tests: Unit 223 passed overall (8 EtaCalculatorTest); Integration 198 passed
Integration: Tracking ITs verify ETA availability in snapshots
Concurrency: N/A
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-026 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: Stable expected-delivery baseline for delay classification remains ACC-028
```

```text
Task: ACC-027
Status: VERIFIED
Implementation: Bounded SSE subscriptions with auth-expiry closing, location sequence metadata and rider-offline notifications.
TDD: Tests accompanied implementation for this reliability hardening; failures corrected before checkpoint
Tests: Unit 227 passed overall (registry and heartbeat tests); Integration 200 passed (11 OrderTrackingIT)
Integration: Real PostgreSQL 17 and Redis 8.2 via Testcontainers
Concurrency: Per-order subscription cap and atomic cleanup rechecks
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-027 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: None
```

```text
Task: ACC-028
Status: VERIFIED
Implementation: Pure deterministic delay classifier with evidence collector and configurable thresholds.
TDD: Tests written alongside implementation for this pure-function design; all scenarios verified
Tests: Unit 241 passed overall (14 DelayClassifierTest); Integration 202 passed (2 DelayClassificationIT)
Integration: Real PostgreSQL 17 and Redis 8.2 via Testcontainers
Concurrency: N/A (read-only classification)
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-028 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: None
```

```text
Task: ACC-029
Status: VERIFIED
Implementation: Authorized read-only support tool services with structured DTOs and immutable request context.
TDD: Tests accompanied implementation; concealment and authorization scenarios verified
Tests: Unit 243 passed overall; Integration 211 passed (9 SupportToolsIT)
Integration: Real PostgreSQL 17 and Redis 8.2 via Testcontainers
Concurrency: N/A (read-only)
Coverage: JaCoCo check passed after adding branch tests
Commit: Recorded in git log (ACC-029 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: Spring AI tool registration remains ACC-030
```

```text
Task: ACC-030-A
Status: VERIFIED (live verification remains blocked)
Implementation: Spring AI ChatClient support endpoint with authorized tools, bounded execution and explicit fallback.
TDD: Tests developed with the integration; mocked provider failure path verified
Tests: Unit 243 passed overall; Integration 218 passed (6 SupportApiIT, 1 SupportProviderFailureIT)
Integration: Real PostgreSQL 17 and Redis 8.2 via Testcontainers; no live model call
Concurrency: Virtual-thread timeout bound around the model call
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-030-A checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: ACC-030-B live tool calling blocked on AI provider credentials (B-003)
```

```text
Task: ACC-033
Status: VERIFIED
Implementation: Dispatch race and recovery verification; fixed a real optimistic-lock defect in the rider access check.
TDD: Initial race run exposed the RACE-18 500 defect and fixture issues; corrected and re-verified
Tests: Unit 245 passed overall; Integration 251 passed (8 DispatchConcurrencyIT, 3 PaymentWebhookConcurrencyIT)
Integration: Real PostgreSQL 17 and Redis 8.2 via Testcontainers; committed fixtures and separate transactions
Concurrency: RACE-01 to RACE-18 all have concurrent evidence; integrity queries clean
Coverage: JaCoCo check passed
Commit: Recorded in git log (ACC-033 checkpoint)
Push/CI: Pushed to origin/main; CI run 51073915489 succeeded
Outstanding issues: REC-04, REC-07 to REC-10 and REC-14 remain partial; ACC-030-B/B-003 open
```

```text
Task: ACC-034
Status: VERIFIED
Implementation: Node.js end-to-end HTTP simulator with signed payments, heartbeats, offer handling and delivery.
TDD: Config, metrics, signing and concurrency-limiter unit tests (9 passed); workflow defects found and fixed during live smoke runs
Tests: Simulator unit 9 passed; mandatory live run 200/200 orders delivered
Integration: Real local backend over HTTP with PostgreSQL 17 and Redis 8.2
Concurrency: 100 rider pollers, concurrent acceptances, bounded request concurrency
Coverage: N/A (standalone simulator; backend JaCoCo unaffected)
Commit: 0a4968f
Push/CI: Pushed to origin/main; backend CI run 51078708563 succeeded (CI does not execute the simulator)
Outstanding issues: ACC-035 evaluation workload pending; ACC-030-B/B-003 open
```

```text
Task: ACC-035
Status: VERIFIED
Implementation: Evaluation workload (300 orders, 100 riders, 2.5 orders/s) with measured submission window, backlog and capacity peaks.
TDD: Workload metrics added after the first passing run to replace assumed values with measurements; simulator unit tests re-verified
Tests: Simulator unit 9 passed; evaluation live run 300/300 orders delivered, 0 HTTP failures
Integration: Real local backend over HTTP with PostgreSQL 17 and Redis 8.2
Concurrency: 100 rider pollers; peak active assignments 5 of 200 capacity; capacity recycled for 300 deliveries
Coverage: N/A (standalone simulator)
Commit: Recorded in git log (ACC-035 checkpoint)
Push/CI: Pushed to origin/main; backend CI does not execute the simulator
Outstanding issues: Final database integrity verified (810 completed assignments = 810 delivered orders, zero violations); ACC-030-B/B-003 open
```

```text
Task: ACC-036
Status: VERIFIED
Implementation: Backend contract and regression gate; no production code changes required.
TDD: N/A (verification gate); regression and contract suites already exist
Tests: Unit/MockMvc 245 passed; Integration 251 passed
Integration: Real PostgreSQL 17 and Redis 8.2 via Testcontainers
Concurrency: ACC-033 race suite passed within the regression run
Coverage: Line 93.78% (min 90%), branch 86.59% (min 85%)
Dependencies: No undeclared or unused declarations; no SNAPSHOTs; Jackson 2 transitive coexistence reviewed
Commit: Recorded in git log (ACC-036 checkpoint)
Push/CI: Pushed to origin/main; CI run pending for this commit
Outstanding issues: ACC-030-B live AI blocked on credentials (B-003); B-004/B-005/B-006 open for deployment and evaluator details
```

---

## 23. Blocker Register

| ID | Blocker or verification item | Affected task | Status |
|---|---|---|---|
| B-001 | Docker hello-world result not confirmed | ACC-001 | RESOLVED (hello-world executed successfully, 2026-12-22) |
| B-002 | Exact dependency compatibility not verified | ACC-001 | RESOLVED (Spring Boot 4.1.4 resolved from Maven Central; Maven Wrapper executes) |
| B-003 | Live AI model and credentials not verified | ACC-030 | RESOLVED (live Gemini tool calling verified locally and on the deployed backend; model gemini-3.5-flash-lite). The key was exposed in prior session output; the owner deferred rotation on 2026-12-23, which is recorded as an accepted security risk rather than a resolved issue. |
| B-004 | Hosting resource and SSE compatibility not verified | ACC-043 / ACC-044 | OPEN (SSE snapshot and live updates verified through Render; free Redis has no persistence and uses allkeys-lru, PostgreSQL-backed recovery is verified, and the owner declined paid plans or a destructive policy reset) |
| B-005 | Additional evaluator payload details, if available | ACC-036 | EXTERNAL DEPENDENCY (no additional payload details were provided; `docs/API_CONTRACT.md` remains the implemented contract pending evaluator clarification) |
| B-006 | Existing Redis GEO discovery supports latitude only within ±85.05112878°, although full-range location metadata is preserved. Evaluation provisioning accepts full-range coordinates, but dispatch at polar latitudes is not supported. | ACC-015 / ACC-036 | OPEN (stale GEO entries are now removed on out-of-range updates; polar dispatch remains unsupported; documented evaluation example uses non-polar coordinates) |

An OPEN verification item does not automatically block unrelated tasks.

When a blocker is resolved, record:

- Resolution.
- Actual verification evidence.
- Affected tasks.
- Remaining limitations.

Do not fabricate a resolution.

---

## 24. Decision Register

Record only significant decisions not already documented in an authoritative specification.

| ID | Decision | Status |
|---|---|---|
| D-001 | Spring Boot backend instead of FastAPI | Approved |
| D-002 | Java 25 baseline | Approved |
| D-003 | Backend-first implementation | Approved |
| D-004 | Requirement-level TDD commits | Approved |
| D-005 | Light and dark frontend themes | Approved |
| D-006 | Modular monolith with PostgreSQL and Redis | Selected |
| D-007 | SSE for tracking | Selected |
| D-008 | Hosting provider selections | Provisional |
| D-009 | Exact dependency versions | Verified for foundation stack (Spring Boot 4.1.4, Testcontainers 2.0.5, JaCoCo 0.8.16); remaining versions provisional |
| D-010 | Performance latency targets | Provisional |
| D-011 | Lifecycle defaults presented to owner: cancellation restrictions, paid ACCEPTED dispatch trigger and authorized idempotent status retries | Approved by owner via "proceed"; see ACC-011 progress |
| D-012 | Late payment after cancellation: record the verified payment and set payment_status only, keep the order CANCELLED, create no dispatch, claim no refund | Approved by owner 2026-12-22 |

Do not interpret a provisional decision as a verified implementation result.

Material changes require owner approval.

---

## 25. Risk Register

| Risk | Impact | Mitigation |
|---|---|---|
| Concurrent assignment races | Critical | Database locks, constraints, race tests |
| Capacity counter inconsistency | Critical | Atomic updates and integrity checks |
| Expired offer acceptance | Critical | Revalidate time after lock acquisition |
| Duplicate payment events | High | Durable event idempotency |
| Worker interruption | High | Durable jobs, leases, recovery |
| Redis location loss | High | Freshness recovery and controlled failure |
| SSE proxy limitations | High | Deployed streaming verification |
| AI provider failure | Medium | Bounded execution and explicit fallback |
| Free-tier hosting sleep | High | Verify worker availability and hosting limits |
| Dependency incompatibility | High | Initialization compatibility gate |
| Excessive frontend scope | Medium | Backend-first feature prioritization |
| Documentation duplication | Medium | Authoritative ownership and targeted reading |
| Excessive Git commits | Low | Requirement-level commit boundaries |

Review risks when they become relevant.

Do not create speculative mitigation infrastructure without a demonstrated need.

---

## 26. Final Acceptance Checklist

### Mandatory Functionality

- [ ] M1: Authentication, authorization and validation.
- [ ] M2: Order lifecycle and idempotency.
- [ ] M3: Rider location and offline detection.
- [ ] M4: Asynchronous dispatch and atomic assignment.
- [ ] M5: Real-time tracking and ETA.
- [ ] M6: Signed idempotent payments.
- [ ] M7: Genuine AI support and delay classification.
- [ ] G1: Dispatch race integration tests.
- [ ] G2: Mandatory simulator.

### Engineering

- [ ] Required PostgreSQL constraints verified.
- [ ] Required Redis behavior verified.
- [ ] Worker recovery verified.
- [ ] Zero double assignments.
- [ ] Zero capacity violations.
- [ ] Zero assignment counter inconsistencies.
- [ ] Backend coverage gates pass.
- [ ] Frontend coverage gate passes.
- [ ] CI passes.
- [ ] No committed secrets.

### Evaluation

- [ ] Exact evaluation actor endpoint works.
- [ ] Exact actor response fields are preserved.
- [ ] Mandatory offers endpoint works.
- [ ] Required order response fields are preserved.
- [ ] Evaluator webhook signature works.
- [ ] 200-order simulator executed.
- [ ] 300-order evaluation workload executed.
- [ ] Actual results documented.

### Deployment

- [ ] Backend publicly accessible.
- [ ] Frontend publicly accessible.
- [ ] OpenAPI /docs accessible.
- [ ] Evaluation mode correctly configured.
- [ ] Background workers operational.
- [ ] Live SSE verified.
- [ ] Live AI tool calling verified.
- [ ] Deployed smoke tests pass.

### Submission

- [ ] README reflects actual implementation.
- [ ] Repository visibility meets submission requirements.
- [ ] Setup instructions verified.
- [ ] Known limitations documented.
- [ ] Demonstration workflow verified.
- [ ] Architecture explanation prepared.
- [ ] Concurrency explanation prepared.
- [ ] Final verified changes pushed.

Check an item only when executable or directly observable evidence exists.

---

## 27. Final Demonstration Sequence

Recommended demonstration:

1. Show application architecture.
2. Generate or authenticate actors.
3. Start rider location updates.
4. Create an order.
5. Replay the same idempotency key.
6. Confirm payment through signed webhook.
7. Accept the order as restaurant.
8. Show asynchronous dispatch.
9. Show rider offer and expiration.
10. Demonstrate concurrent acceptance protection.
11. Accept a valid offer.
12. Display live customer tracking.
13. Complete pickup and delivery.
14. Show capacity release.
15. Ask AI support about actual order state.
16. Show operational delay classification.
17. Present simulator and concurrency results.
18. Explain known limitations.

Do not manually fabricate database state to make the demonstration succeed.

---

## 28. Agent Completion Directive

For every selected task:

- Implement only the approved scope.
- Preserve existing working functionality.
- Use relevant specifications.
- Write and execute meaningful tests.
- Complete the requirement-level TDD cycle.
- Verify applicable quality gates.
- Update the task register.
- Update the execution pointer.
- Commit and push verified changes.
- Report blockers accurately.

Do not stop unnecessarily between routine implementation steps.

Stop and request guidance when:

- A material business rule is unresolved.
- Mandatory evaluator compatibility is uncertain.
- A destructive operation is required.
- Paid infrastructure requires approval.
- Credentials or permissions are unavailable.
- A major architectural change becomes necessary.

Do not claim project completion while mandatory acceptance gates remain unresolved.


# Acciora — Testing Strategy and Quality Assurance

## 1. Document Authority

This document defines how Acciora's requirements are verified.

It is the authoritative reference for:

- Test-driven development.
- Unit and integration testing.
- API contract verification.
- Concurrency testing.
- Infrastructure failure testing.
- Security testing.
- Frontend testing.
- Load testing.
- Evaluation simulation.
- Coverage requirements.
- Requirement completion evidence.

Business behavior originates from REQUIREMENTS.md.

Technical implementation originates from ARCHITECTURE.md.

External interfaces originate from API_CONTRACT.md.

Engineering and Git policies originate from ENGINEERING.md.

Do not modify business rules merely to simplify testing.

---

## 2. Testing Objectives

Testing must demonstrate that:

- Orders follow legal lifecycle transitions.
- Unauthorized actors cannot access protected resources.
- Duplicate requests do not create duplicate orders.
- Payment confirmation requires valid signatures.
- Rider discovery excludes ineligible riders.
- Dispatch executes asynchronously.
- Offer expiration is enforced.
- Orders cannot receive multiple active assignments.
- Rider capacity cannot be exceeded.
- Assignment termination releases capacity exactly once.
- Tracking reflects actual order and rider state.
- AI answers are grounded in authorized application data.
- Infrastructure failures do not silently corrupt business state.
- Mandatory evaluation workloads can be processed reliably.

Prioritize business invariants over superficial coverage.

---

## 3. Testing Architecture

```mermaid
flowchart TD
    A[Quality Verification] --> B[Unit Tests]
    A --> C[Integration Tests]
    A --> D[API Contract Tests]
    A --> E[Concurrency Tests]
    A --> F[Frontend Tests]
    A --> G[End-to-End Tests]
    A --> H[Simulator and Load Tests]
    A --> I[Deployed Smoke Tests]

    B --> J[Domain and Service Logic]
    C --> K[Real PostgreSQL and Redis]
    D --> L[HTTP and Security Contracts]
    E --> M[Transactional Invariants]
    F --> N[Components and Client Behavior]
    G --> O[Complete User Workflows]
    H --> P[Throughput and Integrity]
    I --> Q[Hosting and External Integrations]
```

### 3.1 Test Distribution

| Test category | Primary purpose |
|---|---|
| Unit | Deterministic business logic |
| Integration | Real framework and infrastructure behavior |
| Contract | External HTTP compatibility |
| Concurrency | Race conditions and transactional correctness |
| Frontend | Component and client behavior |
| End-to-end | Complete cross-layer workflows |
| Load | Performance under realistic concurrency |
| Smoke | Deployed environment readiness |

Do not substitute mocked repository tests for database concurrency tests.

---

## 4. Testing Technology

| Tool | Responsibility |
|---|---|
| JUnit | Java test execution |
| Mockito | Isolated dependency mocking |
| AssertJ | Readable assertions |
| Spring Boot Test | Application integration |
| MockMvc | HTTP and controller verification |
| Testcontainers | Real PostgreSQL and Redis |
| Awaitility | Bounded asynchronous assertions |
| JaCoCo | Backend coverage |
| Vitest | Frontend unit and component tests |
| React Testing Library | User-oriented component verification |
| MSW | Frontend HTTP mocking where justified |
| Playwright | Browser end-to-end testing |
| k6 | Concurrent workload and load testing |

Use versions compatible with ENGINEERING.md.

Avoid introducing multiple tools that perform the same responsibility.

---

## 5. Test Organization

```text
backend/src/test/
├── java/com/acciora/
│   ├── auth/
│   ├── customer/
│   ├── restaurant/
│   ├── rider/
│   ├── order/
│   ├── payment/
│   ├── dispatch/
│   ├── tracking/
│   ├── support/
│   ├── operations/
│   ├── evaluation/
│   ├── infrastructure/
│   ├── architecture/
│   └── testsupport/
└── resources/
    ├── application-test.yml
    └── fixtures/

frontend/
├── src/
│   └── feature-specific test files
└── tests/
    └── e2e/

simulator/
├── scenarios/
│   ├── smoke.js
│   ├── baseline.js
│   ├── evaluation.js
│   └── contention.js
├── lib/
│   ├── api.js
│   ├── actors.js
│   ├── payments.js
│   └── assertions.js
└── config/
```

The structure is illustrative.

Create files when actual test requirements justify them.

### 5.1 Naming

| Test type | Naming convention |
|---|---|
| Unit | OrderTransitionPolicyTest |
| Integration | OrderRepositoryIT |
| HTTP integration | OrderApiIT |
| Concurrency | OfferAcceptanceConcurrencyIT |
| Recovery | DispatchRecoveryIT |
| Contract | EvaluationContractIT |
| Frontend | ComponentName.test.tsx |
| Browser E2E | order-lifecycle.spec.ts |

Use descriptive test method names.

Example:

    shouldRejectAcceptanceWhenOfferExpiresDuringLockWait

Avoid names such as test1, testSuccess, or testMethod.

---

## 6. TDD Workflow

### 6.1 Requirement-Level Cycle

```mermaid
flowchart TD
    A[Read requirement and acceptance criteria] --> B[Identify test scenarios]
    B --> C[Write failing tests]
    C --> D[Execute RED verification]
    D --> E[Implement minimum correct behavior]
    E --> F[Execute GREEN verification]
    F --> G[Refactor implementation and tests]
    G --> H[Run regression suite]
    H --> I{Requirement fully verified?}
    I -- No --> B
    I -- Yes --> J[Record evidence]
    J --> K[Commit and push requirement]
```

### 6.2 RED

- Write tests before implementing the selected behavior.
- Confirm the test fails for the intended reason.
- A compilation failure alone is not sufficient behavioral evidence.
- Minimal scaffolding may be created to make tests executable.
- Do not deliberately break unrelated working code.

### 6.3 GREEN

- Implement the minimum correct solution.
- Run the new tests.
- Verify all assertions.
- Do not hardcode outputs merely to satisfy fixtures.
- Do not bypass actual infrastructure when the requirement depends on it.

### 6.4 REFACTOR

- Remove duplication.
- Improve naming and structure.
- Preserve business behavior.
- Improve transaction boundaries where necessary.
- Remove unnecessary complexity.
- Rerun affected tests.

### 6.5 Requirement Completion

One requirement may contain multiple RED-GREEN-REFACTOR cycles.

Do not create a commit for each cycle.

Commit and push only after:

- All selected acceptance criteria pass.
- Relevant integration tests pass.
- Regression checks pass.
- The final diff is reviewed.
- Progress is updated in PLAN.md.

---

## 7. Test Quality Standards

### 7.1 Test Structure

Prefer Arrange-Act-Assert or Given-When-Then.

Tests must clearly identify:

- Initial state.
- Operation being tested.
- Expected result.
- Relevant side effects.
- Required absence of unintended effects.

### 7.2 Determinism

- Inject Clock for time-dependent behavior.
- Use deterministic test data.
- Use seeded randomness where applicable.
- Do not depend on execution order.
- Do not depend on external public services in ordinary CI.
- Do not use arbitrary sleeps to synchronize asynchronous operations.
- Use bounded polling or explicit synchronization.

### 7.3 Assertions

Assert business outcomes rather than implementation details.

For order creation, verify:

- HTTP response.
- Persisted order.
- Initial lifecycle state.
- Idempotency record.
- Required history.
- Required outbox event.

For offer acceptance, verify:

- Assignment record.
- Order assignment uniqueness.
- Rider capacity.
- Offer state.
- Dispatch state.
- Transactional side effects.

### 7.4 Mocking Rules

Mock:

- External AI providers.
- Infrastructure boundaries in unit tests.
- Time abstractions when appropriate.
- Expensive dependencies irrelevant to the tested behavior.

Do not mock:

- PostgreSQL when verifying database constraints.
- Redis when verifying GEO, Streams, TTL, or Lua behavior.
- Transaction management in concurrency tests.
- The domain policy whose behavior is under test.

### 7.5 Regression Tests

Every meaningful defect fix should include a test that reproduces the defect.

The test must fail before the correction and pass afterward.

Do not remove a regression test because the implementation changed internally.

---

## 8. Test Infrastructure

### 8.1 PostgreSQL

Use Testcontainers with a real PostgreSQL image compatible with the deployment baseline.

Requirements:

- Apply Flyway migrations.
- Validate Hibernate mappings.
- Use actual constraints.
- Use real transaction isolation.
- Use separate connections for concurrency tests.

Do not use H2 as a substitute for PostgreSQL integration tests.

### 8.2 Redis

Use a real Redis container for integration tests.

Verify:

- GEO commands.
- Location freshness.
- TTL behavior.
- Atomic scripts.
- Streams consumer groups.
- Pending-message recovery.
- Pub/Sub notifications.

### 8.3 Isolation

Each test must control its own data.

Use:

- Unique identifiers.
- Test-specific fixtures.
- Isolated schemas or controlled cleanup.
- Redis test namespaces.

Do not assume rollback automatically removes data created by background workers.

Concurrency and asynchronous integration tests must use explicit cleanup.

### 8.4 Worker Configuration

Ordinary controller tests may disable background workers.

Dedicated dispatch and recovery tests must enable the actual workers.

Test configuration may shorten polling intervals.

Do not change business invariants between test and evaluation profiles.

### 8.5 External AI

Ordinary automated tests must use controlled provider responses.

A separate live-provider smoke test must verify genuine model tool calling.

Mocked AI tests alone do not satisfy the mandatory AI integration requirement.

---

## 9. Mandatory Test Scenario Registry

The following identifiers organize verification scenarios.

They do not replace requirement identifiers in REQUIREMENTS.md.

A scenario may require multiple parameterized tests.

Do not artificially inflate test counts.

### 9.1 Authentication and Authorization

| ID | Scenario |
|---|---|
| AUTH-01 | Register valid customer |
| AUTH-02 | Normalize email consistently |
| AUTH-03 | Reject duplicate email |
| AUTH-04 | Reject invalid email |
| AUTH-05 | Reject invalid password |
| AUTH-06 | Prevent public privileged registration |
| AUTH-07 | Verify password is stored as a hash |
| AUTH-08 | Login with valid credentials |
| AUTH-09 | Reject invalid credentials |
| AUTH-10 | Reject missing token |
| AUTH-11 | Reject malformed token |
| AUTH-12 | Reject expired token |
| AUTH-13 | Reject invalid JWT signature |
| AUTH-14 | Reject incorrect issuer |
| AUTH-15 | Reject insufficient role |
| AUTH-16 | Prevent cross-customer order access |
| AUTH-17 | Prevent cross-restaurant order modification |
| AUTH-18 | Prevent cross-rider location modification |
| AUTH-19 | Prevent cross-rider offer acceptance |
| AUTH-20 | Enforce disabled-account policy |

### 9.2 Order Creation and Idempotency

| ID | Scenario |
|---|---|
| ORD-01 | Create valid order |
| ORD-02 | Verify initial PLACED status |
| ORD-03 | Derive customer identity from authentication |
| ORD-04 | Reject nonexistent restaurant |
| ORD-05 | Reject unavailable restaurant |
| ORD-06 | Reject invalid coordinates |
| ORD-07 | Reject invalid monetary amount |
| ORD-08 | Reject missing idempotency key |
| ORD-09 | Reject blank or oversized key |
| ORD-10 | Replay equivalent request |
| ORD-11 | Reject conflicting request with same key |
| ORD-12 | Allow independent customer key scopes |
| ORD-13 | Normalize equivalent decimal representations |
| ORD-14 | Preserve original creation response |
| ORD-15 | Concurrent duplicate requests create one order |
| ORD-16 | Failed transaction does not permanently consume key |
| ORD-17 | Persist initial history exactly once |
| ORD-18 | Persist required outbox event atomically |

### 9.3 Order Lifecycle

| ID | Scenario |
|---|---|
| LIFE-01 | Accept paid PLACED order |
| LIFE-02 | Reject acceptance before payment |
| LIFE-03 | Reject acceptance by unrelated restaurant |
| LIFE-04 | Transition ACCEPTED to READY |
| LIFE-05 | Reject PLACED to READY |
| LIFE-06 | Reject pickup before READY |
| LIFE-07 | Reject pickup without active assignment |
| LIFE-08 | Reject pickup by unrelated rider |
| LIFE-09 | Transition READY to PICKED_UP |
| LIFE-10 | Transition PICKED_UP to DELIVERED |
| LIFE-11 | Reject delivery before pickup |
| LIFE-12 | Reject backward transitions |
| LIFE-13 | Reject transitions from terminal states |
| LIFE-14 | Verify approved cancellation transitions |
| LIFE-15 | Reject prohibited cancellation |
| LIFE-16 | Repeat authorized transition without duplicate effects |
| LIFE-17 | Persist transition history |
| LIFE-18 | Release capacity on delivery |
| LIFE-19 | Release capacity on eligible cancellation |
| LIFE-20 | Prevent duplicate capacity release |

Use parameterized tests to cover the complete approved transition matrix.

### 9.4 Payment Webhook

| ID | Scenario |
|---|---|
| PAY-01 | Accept correctly signed webhook |
| PAY-02 | Reject missing signature |
| PAY-03 | Reject malformed signature |
| PAY-04 | Reject incorrect secret |
| PAY-05 | Reject modified request body |
| PAY-06 | Reject expired timestamp |
| PAY-07 | Reject excessive future timestamp |
| PAY-08 | Verify signature tolerance boundaries |
| PAY-09 | Reject malformed verified JSON |
| PAY-10 | Reject unknown order |
| PAY-11 | Reject amount mismatch |
| PAY-12 | Accept equivalent monetary precision |
| PAY-13 | Replay duplicate equivalent event |
| PAY-14 | Reject conflicting event identifier |
| PAY-15 | Prevent duplicate successful payment records |
| PAY-16 | Safely handle unsupported event type |
| PAY-17 | Verify payment does not auto-accept order |
| PAY-18 | Verify late payment cannot reopen cancellation |
| PAY-19 | Roll back incomplete payment processing |
| PAY-20 | Process concurrent duplicate events exactly once at business level |

### 9.5 Rider Location and Availability

| ID | Scenario |
|---|---|
| GEO-01 | Store valid rider location |
| GEO-02 | Update Redis GEO coordinates |
| GEO-03 | Update freshness marker |
| GEO-04 | Reject invalid latitude |
| GEO-05 | Reject invalid longitude |
| GEO-06 | Reject non-finite coordinates |
| GEO-07 | Handle coordinates outside Redis GEO range |
| GEO-08 | Prevent unauthorized location updates |
| GEO-09 | Preserve availability preference |
| GEO-10 | Mark rider offline at approved threshold |
| GEO-11 | Restore online status after new update |
| GEO-12 | Exclude stale GEO members |
| GEO-13 | Prevent stale update overwriting newer location |
| GEO-14 | Prevent future timestamp extending freshness |
| GEO-15 | Avoid cleanup deleting newly refreshed rider |
| GEO-16 | Return controlled failure when Redis write fails |

### 9.6 Dispatch Candidate Selection

| ID | Scenario |
|---|---|
| DSP-01 | Dispatch starts asynchronously |
| DSP-02 | Create durable dispatch job |
| DSP-03 | Select nearest eligible rider |
| DSP-04 | Exclude riders outside search radius |
| DSP-05 | Exclude offline riders |
| DSP-06 | Exclude unavailable riders |
| DSP-07 | Exclude disabled riders |
| DSP-08 | Exclude riders at capacity |
| DSP-09 | Apply deterministic distance tie-breaking |
| DSP-10 | Continue when selected candidate becomes ineligible |
| DSP-11 | Expand candidate search when initial batch is insufficient |
| DSP-12 | Handle no available riders |
| DSP-13 | Retry when eligible riders become available |
| DSP-14 | Avoid duplicate active offers |
| DSP-15 | Stop processing terminal orders |
| DSP-16 | Recover dispatch after temporary Redis failure |

### 9.7 Rider Offers

| ID | Scenario |
|---|---|
| OFFER-01 | Create offer for selected rider |
| OFFER-02 | Apply 30-second offer lifetime |
| OFFER-03 | Retrieve only actionable offers |
| OFFER-04 | Exclude expired offers before cleanup |
| OFFER-05 | Reject acceptance by another rider |
| OFFER-06 | Accept valid pending offer |
| OFFER-07 | Replay successful acceptance safely |
| OFFER-08 | Reject acceptance at expiration boundary |
| OFFER-09 | Reject acceptance after expiration |
| OFFER-10 | Reject unavailable rider |
| OFFER-11 | Reject offline rider |
| OFFER-12 | Reject rider at capacity |
| OFFER-13 | Reject already assigned order |
| OFFER-14 | Reject cancelled order |
| OFFER-15 | Expire pending offer |
| OFFER-16 | Offer order to next eligible rider |
| OFFER-17 | Prevent duplicate expiration side effects |
| OFFER-18 | Reject stale offer after reassignment |

### 9.8 Tracking and ETA

| ID | Scenario |
|---|---|
| TRACK-01 | Authenticate SSE connection |
| TRACK-02 | Enforce order ownership |
| TRACK-03 | Send initial authoritative snapshot |
| TRACK-04 | Publish order status change |
| TRACK-05 | Publish rider assignment |
| TRACK-06 | Publish latest rider coordinates |
| TRACK-07 | Publish ETA updates |
| TRACK-08 | Publish rider offline state |
| TRACK-09 | Send heartbeat |
| TRACK-10 | Reconnect with current snapshot |
| TRACK-11 | Prevent older state overwriting newer state |
| TRACK-12 | Prevent cross-order location leakage |
| TRACK-13 | Clean up disconnected subscriptions |
| TRACK-14 | Handle slow clients with bounded resources |
| TRACK-15 | Deliver terminal event before cleanup |
| TRACK-16 | Close or reauthorize expired authentication |
| ETA-01 | Calculate zero-distance result |
| ETA-02 | Calculate known geographical distance |
| ETA-03 | Apply pre-pickup estimation |
| ETA-04 | Apply post-pickup estimation |
| ETA-05 | Handle missing rider location |
| ETA-06 | Handle stale rider location |
| ETA-07 | Return zero remaining duration after delivery |
| ETA-08 | Preserve original delay baseline |

### 9.9 AI Support and Delay Classification

| ID | Scenario |
|---|---|
| AI-01 | Validate support request |
| AI-02 | Resolve authorized order context |
| AI-03 | Request clarification for ambiguous order |
| AI-04 | Reject unauthorized order access |
| AI-05 | Execute real order information tool |
| AI-06 | Execute real ETA tool |
| AI-07 | Execute real dispatch status tool |
| AI-08 | Execute real delay classification tool |
| AI-09 | Restrict operational tools to ADMIN |
| AI-10 | Reject model-generated identity overrides |
| AI-11 | Resist prompt injection requesting unauthorized data |
| AI-12 | Bound tool invocation count |
| AI-13 | Handle provider timeout |
| AI-14 | Return explicitly identified fallback |
| AI-15 | Report only actually executed tools |
| AI-16 | Verify genuine live-provider tool calling |
| DELAY-01 | Identify pending payment |
| DELAY-02 | Identify restaurant acceptance delay |
| DELAY-03 | Identify preparation delay |
| DELAY-04 | Identify no available rider |
| DELAY-05 | Identify dispatch or offer timeout delay |
| DELAY-06 | Identify pickup delay |
| DELAY-07 | Identify rider offline condition |
| DELAY-08 | Identify delivery delay |
| DELAY-09 | Handle insufficient information |
| DELAY-10 | Apply deterministic reason precedence |

Delay thresholds and reason precedence must follow approved requirements.

### 9.10 Evaluation Contract

| ID | Scenario |
|---|---|
| EVAL-01 | Disable actor generation by default |
| EVAL-02 | Enable endpoint through environment configuration |
| EVAL-03 | Accept exact evaluator request fields |
| EVAL-04 | Return exact required response fields |
| EVAL-05 | Create requested actor counts |
| EVAL-06 | Apply requested rider capacity |
| EVAL-07 | Generate valid role-specific JWTs |
| EVAL-08 | Verify returned IDs match actor resources |
| EVAL-09 | Verify generated restaurant coordinates |
| EVAL-10 | Reject invalid actor counts |
| EVAL-11 | Support required bulk provisioning workload |
| EVAL-12 | Preserve ordinary security and business rules |
| EVAL-13 | Verify required offers response |
| EVAL-14 | Verify required order response fields |
| EVAL-15 | Verify evaluator-compatible payment signature |
| EVAL-16 | Verify public OpenAPI documentation |
| EVAL-17 | Roll back persisted actors and clean partial Redis writes when provisioning fails |
| EVAL-18 | Reject fractional, string-coerced, overflowing and excessive actor counts before persistence |
| EVAL-19 | Preserve full-range initial location metadata without silently clamping polar coordinates into GEO |

---

## 10. Concurrency Testing — Critical Quality Gate

Concurrency tests must use actual PostgreSQL transactions.

A mocked concurrency test cannot establish transactional safety.

### 10.1 Required Scenarios

| ID | Concurrent operations | Required invariant |
|---|---|---|
| RACE-01 | Same order creation key | Exactly one order |
| RACE-02 | Conflicting payloads with same key | One accepted payload |
| RACE-03 | Duplicate payment event | One successful payment |
| RACE-04 | Different payment events for same order | One successful payment |
| RACE-05 | Multiple accepts for same offer | One assignment |
| RACE-06 | Competing assignment operations for same order | At most one active assignment |
| RACE-07 | Rider accepts more offers than capacity | Capacity never exceeded |
| RACE-08 | Offer acceptance versus expiration | No expired acceptance |
| RACE-09 | Offer acceptance versus cancellation | No invalid active assignment |
| RACE-10 | Delivery versus repeated delivery | Capacity released once |
| RACE-11 | Cancellation versus payment | Consistent terminal and payment state |
| RACE-12 | Duplicate dispatch messages | No duplicate actionable offers |
| RACE-13 | Multiple workers claim same job | One valid lease owner |
| RACE-14 | Expired worker lease versus new worker | Stale worker cannot overwrite |
| RACE-15 | Rider refresh versus offline cleanup | Fresh rider remains online |
| RACE-16 | Multiple outbox publishers | Duplicate-safe publication |
| RACE-17 | Acceptance waits beyond offer expiry | Acceptance rejected |
| RACE-18 | Multiple orders release same rider capacity | Counter remains consistent |

### 10.2 Concurrency Test Design

Use:

- ExecutorService or equivalent controlled concurrency.
- CountDownLatch or CyclicBarrier.
- Separate database transactions.
- Separate persistence contexts.
- Explicit lock coordination where required.
- Bounded future completion.
- Final database integrity assertions.

Do not rely on two sequential calls and label them concurrent.

### 10.3 Capacity Contention Example

Test setup:

- One rider with capacity two.
- Five independent eligible orders.
- Five valid offers for that rider.
- Five simultaneous acceptance requests.

Expected result:

- Exactly two successful new assignments.
- Three rejected acceptance operations.
- Rider active_assignments equals two.
- Actual active assignment count equals two.
- No order has multiple active assignments.
- No partial assignment records remain.

Repeat with capacity one and additional approved capacities.

### 10.4 Expiration During Lock Wait

Test setup:

1. Create an offer with controlled expiration.
2. Hold the relevant order lock in transaction A.
3. Start offer acceptance in transaction B.
4. Confirm transaction B is waiting for the lock.
5. Advance authoritative test time beyond expiration.
6. Release transaction A.
7. Verify transaction B rejects acceptance.

The test must demonstrate that expiration is checked after lock acquisition.

### 10.5 Transaction Visibility

Test fixtures must be committed before concurrent worker transactions begin.

Do not wrap the entire concurrency test in one uncommitted test transaction.

Verify final state using a fresh persistence context.

### 10.6 Database Constraint Verification

Test direct persistence attempts that violate:

- Unique active assignment per order.
- Unique payment per order.
- Unique external payment event.
- Unique idempotency scope.
- Rider capacity bounds.
- Required foreign keys.

The database must reject invalid state independently of application validation.

### 10.7 Integrity Queries

The following queries must return no violating rows.

Multiple active assignments:

```sql
SELECT order_id, COUNT(*)
FROM rider_assignments
WHERE status = 'ACTIVE'
GROUP BY order_id
HAVING COUNT(*) > 1;
```

Capacity violations:

```sql
SELECT id, capacity, active_assignments
FROM riders
WHERE active_assignments < 0
   OR active_assignments > capacity;
```

Counter inconsistency:

```sql
SELECT
    r.id,
    r.active_assignments,
    COUNT(a.id) AS actual_assignments
FROM riders r
LEFT JOIN rider_assignments a
    ON a.rider_id = r.id
    AND a.status = 'ACTIVE'
GROUP BY r.id, r.active_assignments
HAVING r.active_assignments <> COUNT(a.id);
```

Terminal orders with active assignments:

```sql
SELECT o.id, o.status, a.id AS assignment_id
FROM orders o
JOIN rider_assignments a ON a.order_id = o.id
WHERE o.status IN ('DELIVERED', 'CANCELLED')
  AND a.status = 'ACTIVE';
```

Run equivalent checks after concurrency tests and simulator workloads.

---

## 11. Reliability and Failure Recovery

### 11.1 Failure Scenario Registry

| ID | Failure | Expected recovery |
|---|---|---|
| REC-01 | Worker fails before database commit | Rollback and retry |
| REC-02 | Worker fails after commit before acknowledgment | Idempotent replay |
| REC-03 | Outbox publisher fails before publication | Event remains recoverable |
| REC-04 | Publisher fails after publication before marking | Duplicate-safe replay |
| REC-05 | Processing lease expires | New worker can recover job |
| REC-06 | Stale worker attempts final update | Lease validation rejects update |
| REC-07 | Redis unavailable during discovery | Dispatch deferred |
| REC-08 | Redis unavailable during location write | Controlled API failure |
| REC-09 | Redis unavailable during acceptance | No unverified new assignment |
| REC-10 | Redis restarts | Fresh location updates restore presence |
| REC-11 | Stream consumer terminates | Pending messages recovered |
| REC-12 | Tracking notification lost | Snapshot recovery |
| REC-13 | SSE connection interrupted | Client reconnects safely |
| REC-14 | Database temporarily unavailable | No fabricated success |
| REC-15 | Application restarts with unfinished jobs | Durable work resumes |
| REC-16 | AI provider unavailable | Explicit fallback or error |
| REC-17 | Deadlock or lock timeout | Bounded safe retry |
| REC-18 | Malformed stream message | Isolated failure, consumer remains operational |

### 11.2 Failure Injection

Use controlled mechanisms such as:

- Test doubles at infrastructure boundaries.
- Test-only failure injection.
- Container stop and restart.
- Network interruption through approved test infrastructure.
- Deliberately interrupted worker processing.

Do not introduce production endpoints that allow arbitrary failure injection.

Do not stop shared development infrastructure during unrelated tests.

### 11.3 Recovery Assertions

Verify both:

- Eventual recovery of valid unfinished work.
- Absence of duplicate or corrupted business state.

A successful retry is insufficient if it creates duplicate side effects.

---

## 12. Security Testing

### 12.1 Authentication and Ownership

Test every protected endpoint for:

- Missing authentication.
- Invalid authentication.
- Insufficient role.
- Unrelated resource ownership.
- Valid authorized access.

Use parameterized tests where appropriate.

### 12.2 Input and Abuse Testing

| ID | Scenario |
|---|---|
| SEC-01 | Malformed UUID |
| SEC-02 | Unsupported enum value |
| SEC-03 | Oversized request |
| SEC-04 | Excessive collection length |
| SEC-05 | Invalid pagination |
| SEC-06 | Unsupported sort field |
| SEC-07 | SQL injection-like input |
| SEC-08 | Client-supplied privileged fields |
| SEC-09 | Unexpected CORS origin |
| SEC-10 | Sensitive fields absent from responses |
| SEC-11 | Stack traces absent from errors |
| SEC-12 | Webhook signature replay |
| SEC-13 | AI prompt injection |
| SEC-14 | SSE unauthorized subscription |
| SEC-15 | Evaluation hook disabled outside evaluation mode |

### 12.3 Rate Limiting

If the optional rate-limiting requirement is implemented, verify:

- Login abuse is restricted.
- AI request abuse is restricted.
- Ordinary rider heartbeat traffic remains functional.
- Different actors are independently identified.
- HTTP 429 includes appropriate retry information.
- Mandatory evaluator workloads remain compatible.

Do not mark optional rate limiting complete without these checks.

---

## 13. API Contract Testing

Contract tests must verify the actual HTTP interface.

Use MockMvc or a real application HTTP server as appropriate.

Verify:

- HTTP methods.
- Exact endpoint paths.
- Required headers.
- Authentication behavior.
- Request field names.
- Response field names and types.
- HTTP status codes.
- Structured error responses.
- Mandatory top-level order fields.
- Mandatory actor-generation response.
- Mandatory rider-offers response.
- Payment signature compatibility.
- SSE content type and event structure.

Do not test only controller methods directly.

### 13.1 OpenAPI Verification

Verify that:

- /docs is accessible.
- /v3/api-docs returns a valid specification.
- Mandatory endpoints appear.
- Authentication requirements are documented.
- Idempotency-Key is documented.
- X-Signature is documented.
- Required payload fields are documented.
- SSE behavior is described.

The generated specification must reflect actual implementation behavior.

---

## 14. Frontend Testing

Frontend behavior is governed by FRONTEND.md.

Prioritize functional correctness over exhaustive visual testing.

### 14.1 Unit and Component Scenarios

| ID | Scenario |
|---|---|
| FE-01 | Login form validation |
| FE-02 | Successful authentication |
| FE-03 | Authentication failure |
| FE-04 | Protected route handling |
| FE-05 | Role-specific navigation |
| FE-06 | Order creation validation |
| FE-07 | Stable idempotency key during retry |
| FE-08 | Order loading and error states |
| FE-09 | Restaurant lifecycle actions |
| FE-10 | Rider availability control |
| FE-11 | Rider location submission |
| FE-12 | Offer countdown |
| FE-13 | Offer acceptance conflict |
| FE-14 | Rider capacity display |
| FE-15 | Tracking snapshot rendering |
| FE-16 | SSE state reconciliation |
| FE-17 | SSE reconnection |
| FE-18 | Stale rider location display |
| FE-19 | AI support response rendering |
| FE-20 | AI fallback identification |
| FE-21 | Administrative operational data |
| FE-22 | Light and dark theme switching |
| FE-23 | Logout clears authenticated state |
| FE-24 | Keyboard-accessible critical interactions |

### 14.2 Frontend Testing Rules

- Test user-visible behavior.
- Prefer accessible selectors.
- Avoid brittle CSS selector assertions.
- Mock HTTP responses at the network boundary.
- Verify loading, empty, error, and success states.
- Do not test framework internals.
- Do not rely solely on snapshot tests.

### 14.3 Tracking Client Tests

Verify:

- SSE parsing across partial network chunks.
- Multiple events within one chunk.
- Heartbeat handling.
- Unknown event tolerance.
- Connection cancellation.
- Reconnection backoff.
- Authentication failure.
- Terminal order cleanup.
- Older events cannot regress current state.

---

## 15. End-to-End Testing

Use Playwright for critical browser workflows.

Use actual backend infrastructure for full integration scenarios.

### 15.1 Required Workflows

| ID | Workflow |
|---|---|
| E2E-01 | Customer authenticates and creates order |
| E2E-02 | Verified payment enables restaurant acceptance |
| E2E-03 | Restaurant accepts and prepares order |
| E2E-04 | Rider receives and accepts offer |
| E2E-05 | Rider completes pickup and delivery |
| E2E-06 | Customer receives live tracking updates |
| E2E-07 | Customer views grounded AI support |
| E2E-08 | Administrator views operational delays |
| E2E-09 | Unauthorized navigation and API access are rejected |
| E2E-10 | Cancellation releases applicable rider capacity |

Use evaluator-compatible provisioning to create isolated actors.

Do not manually insert completed assignments to bypass dispatch in full-workflow tests.

Payment confirmation may use the signed test webhook.

This is a simulated payment event, not a real financial transaction.

---

## 16. Simulator Architecture

The simulator must exercise actual deployed or local HTTP endpoints.

It must not directly manipulate application database state to fabricate successful workflows.

```mermaid
flowchart TD
    A[Simulator configuration] --> B[Generate actors]
    B --> C[Start rider location updates]
    B --> D[Generate orders]
    D --> E[Send signed payment events]
    E --> F[Restaurant acceptance]
    F --> G[Async dispatch]
    G --> H[Rider offer polling]
    H --> I[Concurrent acceptance]
    I --> J[Pickup and delivery]
    J --> K[Collect results]
    K --> L[Verify business invariants]
    L --> M[Produce report]
```

### 16.1 Simulator Capabilities

- Configurable base URL.
- Configurable actor counts.
- Configurable order count.
- Configurable rider capacity.
- Configurable arrival rate.
- Configurable scenario duration.
- Rider location updates every five seconds.
- Signed payment webhook generation.
- Restaurant lifecycle actions.
- Rider offer polling.
- Concurrent acceptance.
- Pickup and delivery simulation.
- Configurable ignored offers.
- Configurable offline riders.
- Request latency measurement.
- Business outcome reporting.
- Reproducible random seed where practical.

### 16.2 Simulator Safety

- Target only approved local or evaluation environments.
- Require explicit configuration for deployed load testing.
- Never target unrelated production services.
- Use unique actor and operation identities.
- Do not delete unrelated data.
- Do not print access tokens or credentials in reports.

---

## 17. Load and Evaluation Scenarios

### 17.1 Scenario A — Smoke

| Parameter | Value |
|---|---|
| Riders | 2 |
| Restaurants | 1 |
| Customers | 2 |
| Orders | 4 |
| Rider capacity | 2 |

Purpose:

Verify the complete integration workflow before larger workloads.

### 17.2 Scenario B — Mandatory Simulator

| Parameter | Value |
|---|---|
| Riders | 100 |
| Orders | 200 |
| Rider capacity | 2 |
| Location interval | 5 seconds |

Purpose:

Satisfy the mandatory simulator requirement and verify normal dispatch behavior.

### 17.3 Scenario C — Evaluation Workload

| Parameter | Value |
|---|---|
| Riders | 100 |
| Orders | 300 |
| Rider capacity | 2 |
| Order submission window | 120 seconds |
| Location interval | 5 seconds |

Purpose:

Reproduce the stated evaluator workload.

With 100 riders and capacity two, only 200 simultaneous active assignments are possible.

Therefore, the simulator must complete deliveries and release capacity during the workload if all 300 orders are expected to receive assignments.

Orders waiting for available capacity are not automatically correctness failures.

Report assignment throughput and backlog honestly.

### 17.4 Scenario D — Capacity Contention

| Parameter | Value |
|---|---|
| Riders | 1–10 |
| Orders | Greater than total rider capacity |
| Acceptance pattern | Highly concurrent |
| Delivery completion | Initially disabled |

Purpose:

Verify that excessive demand never causes capacity overflow.

### 17.5 Scenario E — Offer Timeout

Configure selected riders to ignore offers.

Verify:

- Offers expire after the required duration.
- Expired offers cannot be accepted.
- Dispatch attempts the next eligible rider.
- The same order is not assigned twice.
- No sleeping thread is allocated per offer.

### 17.6 Scenario F — Offline Riders

Stop location updates for selected riders.

Verify:

- Riders become offline after the approved threshold.
- New offers exclude offline riders.
- Existing assignments remain consistent.
- Tracking identifies stale or offline locations.
- Fresh updates restore online eligibility.

### 17.7 Scenario G — Sustained City Traffic

The stated city workload is 50,000 orders per day.

Average order arrival rate:

    50,000 / 86,400 = approximately 0.58 orders per second

The average does not represent peak demand.

Test proposed burst rates separately:

| Scenario | Orders per second |
|---|---|
| Average approximation | 0.58 |
| Evaluation submission rate | 2.5 |
| Proposed elevated load | 5 |
| Proposed stress load | 10 |

Higher rates are engineering stress targets, not mandatory evaluator guarantees.

Increase load gradually.

Do not claim production capacity from a short benchmark.

---

## 18. Performance Metrics

Collect:

| Metric | Meaning |
|---|---|
| HTTP request count | Total executed requests |
| Unexpected error rate | Unplanned API failures |
| p50 latency | Median response duration |
| p95 latency | Tail response duration |
| p99 latency | Extreme tail response duration |
| Order creation throughput | Successful orders per second |
| Assignment throughput | Successful assignments per second |
| Assignment latency | Acceptance eligibility to assignment |
| Offer creation latency | Dispatch eligibility to first offer |
| Offer expiration count | Timed-out offers |
| Pending dispatch jobs | Unfinished dispatch work |
| Location update throughput | Successful location updates |
| Tracking propagation latency | State change to client notification |
| Double assignments | Integrity violations |
| Capacity violations | Integrity violations |
| Counter inconsistencies | Integrity violations |

Separate expected business conflicts from unexpected infrastructure errors.

For example, rejecting an acceptance because a rider is at capacity is expected behavior.

Do not classify it as an application crash.

### 18.1 Proposed Performance Targets

| Metric | Initial target |
|---|---|
| Double assignments | 0 |
| Capacity violations | 0 |
| Counter inconsistencies | 0 |
| Unexpected HTTP 5xx | Less than 1% |
| Order creation p95 | Under 500 ms |
| Rider location p95 | Under 250 ms |
| Offer acceptance p95 | Under 500 ms |
| First offer for eligible order | Under 3 seconds |
| Tracking propagation | Under 2 seconds |

These latency targets are provisional engineering objectives.

Mandatory integrity targets are non-negotiable.

Record actual results, including missed performance targets.

Do not loosen correctness constraints to improve latency.

---

## 19. Coverage Policy

### 19.1 Coverage Targets

| Area | Target |
|---|---|
| Backend line coverage | At least 90% |
| Backend branch coverage | At least 85% |
| Frontend line coverage | At least 75% |
| Mandatory acceptance criteria | 100% verified |
| Critical concurrency scenarios | 100% verified |
| Mandatory API contract scenarios | 100% verified |

These targets measure different qualities.

High line coverage does not prove concurrency safety or correct authorization.

### 19.2 Coverage Exclusions

Only exclude code with a justified reason, such as:

- Generated sources.
- Framework-generated classes.
- Trivial application bootstrap.
- Purely generated mapping code.

Do not exclude:

- Domain policies.
- Application services.
- Payment verification.
- Dispatch logic.
- Authorization.
- ETA calculation.
- Delay classification.
- Failure recovery.

### 19.3 Coverage Enforcement

Configure JaCoCo verification in Maven.

Configure Vitest coverage thresholds.

Do not reduce thresholds merely to obtain a passing build.

Any temporary exception must be explicitly documented and resolved before final acceptance.

### 19.4 Test Count

The scenario registry defines the required behavior coverage.

Do not target an arbitrary number of test methods.

Use parameterized tests to verify related cases efficiently.

A smaller meaningful test suite is preferable to hundreds of redundant assertions.

---

## 20. Test Execution Commands

### 20.1 Backend

Run unit tests:

```bat
cd backend
mvnw.cmd test
```

Run complete verification:

```bat
mvnw.cmd clean verify
```

Run a selected unit test:

```bat
mvnw.cmd -Dtest=OrderTransitionPolicyTest test
```

Run a selected integration test:

```bat
mvnw.cmd -Dit.test=OfferAcceptanceConcurrencyIT verify
```

Configure Maven Surefire and Failsafe consistently with test naming.

### 20.2 Frontend

```bash
cd frontend
npm test
npm test -- --coverage
npm run typecheck
npm run lint
npm run build
```

Browser tests:

```bash
npm run test:e2e
```

`npm test` runs Vitest. The coverage command matches CI.

### 20.3 Simulator

From `simulator/`, run `npm test` for simulator unit tests. The `smoke`, `mandatory`, `evaluation`, and `contention` npm scripts execute real HTTP workloads and require a properly configured, explicitly approved target. See the [README](../README.md#testing-and-evaluation) and `simulator/lib/config.js` for safety and options. Do not execute a workload against a remote target without explicit authorization and a data-preservation plan.

---

## 21. Deployed Smoke Testing

After deployment, verify:

- Public backend health.
- Public OpenAPI documentation.
- Frontend accessibility.
- Authentication.
- Evaluation actor generation.
- Rider location submission.
- Order creation and idempotency.
- Signed payment processing.
- Restaurant acceptance.
- Asynchronous dispatch.
- Rider offer acceptance.
- Live SSE tracking.
- Genuine AI tool calling.
- Delivery completion.
- Capacity release.

Verify SSE through the actual hosting proxy.

Verify the backend can continue processing dispatch work after the original HTTP request finishes.

Verify database and Redis connection stability.

A successful local test suite does not replace deployed verification.

---

## 22. Test Evidence and Reporting

Record requirement-level evidence in PLAN.md.

Do not create a separate Markdown report for every test execution.

A completion record should contain:

```text
Requirement: <requirement identifier>
Status: VERIFIED
RED: Expected failure reproduced
GREEN: Relevant tests passed
REFACTOR: Completed and reverified
Unit tests: <actual result>
Integration tests: <actual result>
Concurrency tests: <actual result or not applicable>
Coverage: <actual measurement>
Regression: <actual result>
Commit: <actual Git SHA after commit>
Push: <confirmed result>
Outstanding issues: <none or specific issue>
```

Never invent test counts or coverage values.

Use NOT RUN, BLOCKED, or NOT APPLICABLE where appropriate.

Generated test reports should remain build artifacts unless specifically required for submission.

### 22.1 Simulator Report

Include:

- Environment and application revision.
- Scenario configuration.
- Start and end timestamps.
- Actor counts.
- Orders attempted and created.
- Payments processed.
- Offers generated.
- Assignments completed.
- Deliveries completed.
- Pending orders.
- Expected business conflicts.
- Unexpected errors.
- Latency percentiles.
- Integrity violation counts.
- Known infrastructure limitations.

Do not omit failed requests from reported statistics.

---

## 23. Failure Triage

When a test fails:

1. Identify the failing requirement.
2. Inspect the exact assertion and failure output.
3. Determine whether the defect is in implementation, test, configuration, or infrastructure.
4. Reproduce the failure.
5. Apply a targeted correction.
6. Rerun the affected test.
7. Run relevant regression tests.
8. Record unresolved blockers.

Do not:

- Randomly change dependencies.
- Disable security.
- Remove database constraints.
- Increase timeouts indefinitely.
- Delete assertions.
- Replace real infrastructure with mocks.
- Mark a failing test as skipped without justification.
- Modify unrelated modules.

---

## 24. Final Acceptance Gates

| Gate | Required evidence |
|---|---|
| QG-01 | All mandatory requirements verified |
| QG-02 | Mandatory API contracts pass |
| QG-03 | Authentication and ownership tests pass |
| QG-04 | Order lifecycle tests pass |
| QG-05 | Idempotency and payment tests pass |
| QG-06 | Real PostgreSQL concurrency tests pass |
| QG-07 | Zero double assignments |
| QG-08 | Zero rider capacity violations |
| QG-09 | Zero assignment counter inconsistencies |
| QG-10 | Offer timeout and redispatch verified |
| QG-11 | Redis location freshness verified |
| QG-12 | Worker and outbox recovery verified |
| QG-13 | Real-time tracking verified |
| QG-14 | Genuine AI tool calling verified |
| QG-15 | Mandatory 200-order simulator executed |
| QG-16 | 300-order evaluation workload executed |
| QG-17 | Coverage thresholds satisfied |
| QG-18 | Frontend build and critical workflows pass |
| QG-19 | CI passes |
| QG-20 | Deployed smoke tests pass |

Optional bonus requirements have independent acceptance criteria.

Do not delay mandatory completion merely to pursue optional features.

---

## 25. Final Testing Directive

Acciora must demonstrate correctness through executable evidence.

Unit tests establish business logic.

Integration tests establish real infrastructure behavior.

Concurrency tests establish assignment and capacity safety.

Contract tests establish evaluator compatibility.

Simulator tests establish workload behavior.

Deployed smoke tests establish operational readiness.

Coverage is a supporting quality metric, not a substitute for meaningful verification.

Complete the entire requirement-level TDD cycle before committing and pushing.

Never fabricate verification results or claim production readiness without evidence.

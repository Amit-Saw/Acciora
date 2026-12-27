
# Acciora — System Architecture and Technical Design

## 1. Document Authority

This document is the authoritative reference for Acciora's technical architecture.

Related documents:

| Document | Responsibility |
|---|---|
| AGENTS.md | Agent operating instructions |
| REQUIREMENTS.md | Business rules and acceptance criteria |
| API_CONTRACT.md | External interface specifications |
| ENGINEERING.md | Technology versions and engineering standards |
| TESTING.md | Verification procedures and test scenarios |
| FRONTEND.md | Frontend architecture and user experience |
| PLAN.md | Current status and future work |

Business decisions marked as proposed in REQUIREMENTS.md remain subject to owner approval.

Technical defaults introduced in this document must not override mandatory evaluation requirements.

---

## 2. Architectural Objectives

The architecture must provide:

- Strong consistency for orders, payments, assignments, and capacity.
- Asynchronous rider dispatch.
- Safe concurrent offer acceptance.
- Durable recovery from worker and application failures.
- Efficient geospatial rider discovery.
- Real-time delivery tracking.
- Genuine AI tool calling.
- Clear module boundaries.
- Independent component testability.
- Reproducible local and deployed environments.
- Minimal infrastructure complexity appropriate for a hackathon.

### 2.1 Architectural Style

Acciora uses a feature-based modular monolith.

The backend is a single Spring Boot application containing independently organized business modules and background workers.

Do not introduce independent microservices, Kafka, Kubernetes, service meshes, or distributed transaction coordinators without explicit approval.

The application should remain horizontally scalable where practical, but initial deployment may use one application instance.

Correctness must not depend on having only one instance.

---

## 3. Technology Architecture

| Layer | Technology | Responsibility |
|---|---|---|
| Backend | Java 25 LTS, Spring Boot | Application runtime |
| HTTP | Spring MVC | REST endpoints |
| Security | Spring Security, JWT | Authentication and authorization |
| Persistence | Spring Data JPA, Hibernate | Durable domain state |
| Database | PostgreSQL | Authoritative business data |
| Migrations | Flyway | Version-controlled schema evolution |
| Geospatial | Redis GEO | Nearby rider discovery |
| Ephemeral state | Redis | Location freshness and availability projections |
| Messaging | Redis Streams | Asynchronous dispatch delivery |
| Event distribution | Redis Pub/Sub | Cross-instance tracking notifications |
| Reliability | Transactional outbox | Durable event publication |
| Real-time | Spring MVC SSE | Order tracking |
| AI | Spring AI | Model integration and tool calling |
| API documentation | SpringDoc OpenAPI | Evaluator-facing documentation |
| Frontend | React, TypeScript, Vite | User interfaces |
| Mapping | Leaflet | Rider and delivery visualization |
| Testing | JUnit, Mockito, Testcontainers | Automated verification |
| Build | Maven Wrapper | Reproducible backend builds |
| Infrastructure | Docker Compose | Local dependencies |

Exact compatible versions are maintained in ENGINEERING.md.

---

## 4. High-Level System Architecture

```mermaid
flowchart LR
    C[Customer]
    R[Restaurant]
    D[Rider]
    A[Administrator]
    E[Evaluation Client]

    C --> UI[React Frontend]
    R --> UI
    D --> UI
    A --> UI

    UI --> API[Spring Boot REST API]
    E --> API
    P[Payment Provider or Simulator] --> API

    subgraph Backend[Acciora Modular Monolith]
        API --> SEC[Security and Validation]
        SEC --> MOD[Business Modules]
        MOD --> DB[(PostgreSQL)]
        MOD --> GEO[Location Service]
        GEO --> REDIS[(Redis)]
        DB --> OUT[Outbox Publisher]
        OUT --> STREAM[Redis Streams]
        STREAM --> WORKER[Dispatch Worker]
        WORKER --> GEO
        WORKER --> DB
        WORKER --> MOD
        OUT --> PUB[Redis Pub/Sub]
        GEO --> PUB
        PUB --> SSE[SSE Tracking Service]
        MOD --> AI[Spring AI Support]
        AI --> TOOLS[Authorized Read-Only Tools]
        TOOLS --> MOD
    end

    AI --> LLM[External AI Provider]
    SSE --> UI
    SSE --> E
```

### 4.1 Communication Rules

- Frontend communicates through documented REST and SSE interfaces.
- PostgreSQL owns durable business state.
- Redis supports geospatial discovery, messaging, and ephemeral state.
- Workers execute asynchronously from HTTP requests.
- AI tools access application services rather than unrestricted repositories.
- External AI requests must not hold database transactions open.
- Internal event publication must not expose uncommitted business changes.

---

## 5. Repository Structure

```text
Acciora/
├── AGENTS.md
├── README.md
├── .gitignore
├── .env.example
├── compose.yaml
├── .github/
│   └── workflows/
│       └── ci.yml
├── docs/
│   ├── REQUIREMENTS.md
│   ├── ARCHITECTURE.md
│   ├── API_CONTRACT.md
│   ├── ENGINEERING.md
│   ├── TESTING.md
│   ├── FRONTEND.md
│   └── PLAN.md
├── backend/
│   ├── pom.xml
│   ├── mvnw
│   ├── mvnw.cmd
│   ├── .mvn/
│   ├── Dockerfile
│   └── src/
│       ├── main/
│       │   ├── java/com/acciora/
│       │   └── resources/
│       │       ├── application.yml
│       │       ├── application-local.yml
│       │       └── db/migration/
│       └── test/
│           ├── java/com/acciora/
│           └── resources/
├── frontend/
│   ├── package.json
│   ├── package-lock.json
│   ├── src/
│   └── tests/
└── simulator/
    ├── scenarios/
    ├── lib/
    └── config/
```

Rules:

- Maintain a single repository.
- Keep tests alongside their respective applications.
- Keep simulator code separate from production application code.
- Do not commit generated build artifacts, coverage reports, or secrets.
- Add directories only when required by actual implementation.

---

## 6. Backend Package Structure

Base package: `com.acciora`

```text
com.acciora/
├── AccioraApplication.java
├── auth/
├── customer/
├── restaurant/
├── rider/
├── order/
├── payment/
├── dispatch/
├── tracking/
├── support/
├── operations/
├── evaluation/
├── infrastructure/
│   ├── persistence/
│   ├── redis/
│   ├── messaging/
│   └── configuration/
└── shared/
    ├── error/
    ├── security/
    ├── validation/
    ├── time/
    └── event/
```

A feature module may contain the following internal packages where justified:

```text
order/
├── api/
│   ├── OrderController.java
│   └── dto/
├── application/
│   ├── OrderService.java
│   └── OrderQueryService.java
├── domain/
│   ├── Order.java
│   ├── OrderStatus.java
│   └── OrderTransitionPolicy.java
└── persistence/
    └── OrderRepository.java
```

This structure is a reference, not a requirement to create empty packages.

Small modules may use fewer layers.

Do not create separate domain and persistence representations for every entity unless the separation provides meaningful value.

### 6.1 Dependency Direction

```mermaid
flowchart TD
    API[API Layer] --> APP[Application Layer]
    APP --> DOMAIN[Domain Rules]
    APP --> REPO[Persistence Boundary]
    APP --> INFRA[Infrastructure Boundary]
    REPO --> DB[(PostgreSQL)]
    INFRA --> EXT[Redis and External Services]
```

Rules:

- Controllers depend on application services.
- Application services coordinate business operations.
- Domain policies contain deterministic business rules.
- Repositories encapsulate persistence operations.
- Infrastructure components handle external systems.
- Domain logic must not depend on controllers or HTTP request objects.
- Cross-module dependencies must not create circular bean dependencies.

---

## 7. Module Responsibilities

| Module | Ownership |
|---|---|
| auth | User identities, credentials, JWT issuance and authentication |
| customer | Customer profile and customer-specific queries |
| restaurant | Restaurant profile, pickup location and availability |
| rider | Rider profile, capacity, availability and location |
| order | Order creation, lifecycle, ownership and idempotency |
| payment | Webhook verification and payment confirmation |
| dispatch | Dispatch jobs, candidate selection, offers and assignments |
| tracking | SSE subscriptions, snapshots and ETA calculation |
| support | AI orchestration, tools and delay classification |
| operations | Administrative read models and operational metrics |
| evaluation | Controlled evaluator actor generation |
| infrastructure | Redis, outbox publishing and external configuration |
| shared | Common errors, time abstractions and genuinely reusable contracts |

### 7.1 Cross-Module Access

A module must not arbitrarily manipulate another module's entities.

Use narrowly scoped application services or approved transactional coordination.

For operations spanning multiple modules, one application service must own the complete transaction.

Example:

Offer acceptance may require order, rider, offer, and assignment data.

The dispatch application service owns this transaction and coordinates the required persistence operations through approved module boundaries.

Do not split an atomic business operation into multiple independently committed service calls.

### 7.2 Module Dependency Overview

```mermaid
flowchart TD
    AUTH[Auth]
    CUSTOMER[Customer]
    RESTAURANT[Restaurant]
    RIDER[Rider]
    ORDER[Order]
    PAYMENT[Payment]
    DISPATCH[Dispatch]
    TRACKING[Tracking]
    SUPPORT[Support]
    OPS[Operations]
    EVAL[Evaluation]

    CUSTOMER --> AUTH
    RESTAURANT --> AUTH
    RIDER --> AUTH
    ORDER --> CUSTOMER
    ORDER --> RESTAURANT
    PAYMENT --> ORDER
    DISPATCH --> ORDER
    DISPATCH --> RIDER
    TRACKING --> ORDER
    TRACKING --> RIDER
    TRACKING --> DISPATCH
    SUPPORT --> TRACKING
    SUPPORT --> ORDER
    SUPPORT --> PAYMENT
    OPS --> SUPPORT
    OPS --> DISPATCH
    EVAL --> AUTH
    EVAL --> CUSTOMER
    EVAL --> RESTAURANT
    EVAL --> RIDER
```

Order lifecycle operations may invoke a shared transactional fulfillment coordinator where assignment termination is required.

Avoid direct circular service dependencies between order and dispatch.

---

## 8. Data Ownership

| Data | Authoritative source | Supporting representation |
|---|---|---|
| User identity | PostgreSQL | JWT claims |
| Restaurant information | PostgreSQL | Optional cache |
| Order lifecycle | PostgreSQL | Tracking snapshot |
| Order total | PostgreSQL | None |
| Payment confirmation | PostgreSQL | None |
| Rider capacity | PostgreSQL | Redis projection if justified |
| Active assignments | PostgreSQL | Redis projection if justified |
| Rider availability preference | PostgreSQL | Redis projection |
| Latest rider location | Redis | Optional durable checkpoint |
| Rider location freshness | Redis | Derived online state |
| Dispatch workflow | PostgreSQL | Redis Streams |
| Rider offers | PostgreSQL | Optional Redis notification |
| Durable business events | PostgreSQL outbox | Redis Streams or Pub/Sub |
| SSE subscriptions | Application memory | Redis Pub/Sub distribution |

Redis must not independently authorize payment confirmation, rider assignment, or capacity consumption.

When Redis information conflicts with durable business state, PostgreSQL governs durable business decisions.

---

## 9. Database Design

### 9.1 Database Conventions

- PostgreSQL is the primary relational database.
- Use UUID identifiers for business entities.
- Use UTC timestamps with `TIMESTAMPTZ`.
- Use `NUMERIC(12,2)` for monetary amounts.
- Use Java `BigDecimal` for monetary calculations.
- Use explicit foreign keys and database constraints.
- Use string-based enum persistence.
- Do not persist Java enum ordinal values.
- Use Flyway migrations for all schema changes.
- Disable automatic schema mutation by Hibernate.
- Validate entity mappings against the migrated schema.
- Use optimistic version fields where appropriate.
- Do not use optimistic locking as the sole protection for assignment capacity.

The schema below defines the initial logical design.

Exact SQL migrations must preserve these constraints and relationships.

### 9.2 Entity Relationship Diagram

```mermaid
erDiagram
    USERS ||--o| CUSTOMERS : represents
    USERS ||--o| RESTAURANTS : represents
    USERS ||--o| RIDERS : represents
    CUSTOMERS ||--o{ ORDERS : places
    RESTAURANTS ||--o{ ORDERS : prepares
    ORDERS ||--o{ ORDER_ITEMS : contains
    ORDERS ||--o{ ORDER_STATUS_HISTORY : records
    ORDERS ||--o{ IDEMPOTENCY_KEYS : references
    ORDERS ||--o{ PAYMENT_EVENTS : receives
    ORDERS ||--o| PAYMENTS : confirms
    ORDERS ||--o| DISPATCH_JOBS : schedules
    ORDERS ||--o{ RIDER_OFFERS : generates
    RIDERS ||--o{ RIDER_OFFERS : receives
    ORDERS ||--o{ RIDER_ASSIGNMENTS : has
    RIDERS ||--o{ RIDER_ASSIGNMENTS : fulfills
    RIDER_OFFERS ||--o| RIDER_ASSIGNMENTS : produces
```

### 9.3 `users`

| Column | Type | Constraint |
|---|---|---|
| id | UUID | Primary key |
| email | VARCHAR(255) | Unique, normalized, not null |
| password_hash | VARCHAR(255) | Not null |
| role | VARCHAR(30) | Supported role |
| enabled | BOOLEAN | Not null |
| created_at | TIMESTAMPTZ | Not null |
| updated_at | TIMESTAMPTZ | Not null |

Rules:

- Normalize email consistently before persistence and lookup.
- Never store plaintext passwords.
- Role changes must not be accepted through ordinary profile updates.
- Disabled users must not gain new authenticated access.

### 9.4 `customers`

| Column | Type | Constraint |
|---|---|---|
| id | UUID | Primary key |
| user_id | UUID | Unique FK to users |
| display_name | VARCHAR(120) | Not null |
| created_at | TIMESTAMPTZ | Not null |

### 9.5 `restaurants`

| Column | Type | Constraint |
|---|---|---|
| id | UUID | Primary key |
| user_id | UUID | Unique FK to users |
| name | VARCHAR(160) | Not null |
| latitude | DOUBLE PRECISION | Valid latitude |
| longitude | DOUBLE PRECISION | Valid longitude |
| address | VARCHAR(500) | Optional |
| enabled | BOOLEAN | Not null |
| accepting_orders | BOOLEAN | Not null |
| created_at | TIMESTAMPTZ | Not null |
| updated_at | TIMESTAMPTZ | Not null |

### 9.6 `riders`

| Column | Type | Constraint |
|---|---|---|
| id | UUID | Primary key |
| user_id | UUID | Unique FK to users |
| display_name | VARCHAR(120) | Not null |
| capacity | INTEGER | Greater than zero |
| active_assignments | INTEGER | Between zero and capacity |
| available | BOOLEAN | Not null |
| enabled | BOOLEAN | Not null |
| version | BIGINT | Not null |
| created_at | TIMESTAMPTZ | Not null |
| updated_at | TIMESTAMPTZ | Not null |

Mandatory constraint:

```sql
CHECK (
    capacity > 0
    AND active_assignments >= 0
    AND active_assignments <= capacity
)
```

`active_assignments` is a transactional counter.

Its value must equal the number of active assignments associated with the rider.

Every assignment creation and termination must update the counter in the same database transaction.

No independent counter update is permitted.

### 9.7 `orders`

| Column | Type | Constraint |
|---|---|---|
| id | UUID | Primary key |
| customer_id | UUID | FK to customers |
| restaurant_id | UUID | FK to restaurants |
| status | VARCHAR(30) | Supported fulfillment status |
| payment_status | VARCHAR(30) | Supported payment status |
| total | NUMERIC(12,2) | Non-negative |
| currency | CHAR(3) | Not null |
| delivery_latitude | DOUBLE PRECISION | Valid latitude |
| delivery_longitude | DOUBLE PRECISION | Valid longitude |
| delivery_address | VARCHAR(500) | Optional |
| pickup_latitude | DOUBLE PRECISION | Valid latitude |
| pickup_longitude | DOUBLE PRECISION | Valid longitude |
| created_at | TIMESTAMPTZ | Not null |
| updated_at | TIMESTAMPTZ | Not null |
| accepted_at | TIMESTAMPTZ | Nullable |
| ready_at | TIMESTAMPTZ | Nullable |
| picked_up_at | TIMESTAMPTZ | Nullable |
| delivered_at | TIMESTAMPTZ | Nullable |
| cancelled_at | TIMESTAMPTZ | Nullable |
| cancellation_reason | VARCHAR(500) | Nullable |
| version | BIGINT | Not null |

Pickup coordinates are captured when the order is created.

Later restaurant profile changes must not silently alter the pickup destination of an existing order.

The order total is immutable after successful creation.

### 9.8 `order_items`

Include this table when order contents are represented as individual items.

| Column | Type | Constraint |
|---|---|---|
| id | UUID | Primary key |
| order_id | UUID | FK to orders |
| item_name | VARCHAR(160) | Not null |
| quantity | INTEGER | Greater than zero |
| unit_price | NUMERIC(12,2) | Non-negative |

Item information represents an order-time snapshot.

Do not introduce a complete menu management subsystem unless approved.

Order creation payload compatibility takes precedence over optional item modeling.

### 9.9 `order_status_history`

| Column | Type | Constraint |
|---|---|---|
| id | UUID | Primary key |
| order_id | UUID | FK to orders |
| previous_status | VARCHAR(30) | Nullable for creation |
| new_status | VARCHAR(30) | Not null |
| actor_user_id | UUID | Nullable for system events |
| reason | VARCHAR(500) | Nullable |
| occurred_at | TIMESTAMPTZ | Not null |

History records are append-only.

Repeated idempotent status requests must not create duplicate transition records.

### 9.10 `idempotency_keys`

| Column | Type | Constraint |
|---|---|---|
| id | UUID | Primary key |
| customer_id | UUID | FK to customers |
| operation | VARCHAR(80) | Not null |
| idempotency_key | VARCHAR(255) | Not null |
| request_hash | CHAR(64) | Not null |
| order_id | UUID | FK to orders, nullable during creation |
| response_status | INTEGER | Nullable during creation |
| response_body | JSONB | Nullable during creation |
| created_at | TIMESTAMPTZ | Not null |

Unique constraint:

```sql
UNIQUE (customer_id, operation, idempotency_key)
```

The record and successful order creation must commit atomically.

Store the original response representation when necessary to provide stable replay semantics.

Do not regenerate an original creation response using a later order state.

### 9.11 `payments`

| Column | Type | Constraint |
|---|---|---|
| id | UUID | Primary key |
| order_id | UUID | Unique FK to orders |
| external_event_id | VARCHAR(255) | Unique |
| amount | NUMERIC(12,2) | Non-negative |
| currency | CHAR(3) | Not null |
| status | VARCHAR(30) | Not null |
| confirmed_at | TIMESTAMPTZ | Not null |

This table represents the authoritative successful payment confirmation.

One order may have at most one successful payment record.

The order payment status and payment record must be updated atomically.

### 9.12 `payment_events`

| Column | Type | Constraint |
|---|---|---|
| id | UUID | Primary key |
| external_event_id | VARCHAR(255) | Unique |
| order_id | UUID | Nullable FK to orders |
| event_type | VARCHAR(100) | Not null |
| payload_hash | CHAR(64) | Not null |
| processing_status | VARCHAR(30) | Not null |
| failure_reason | VARCHAR(250) | Nullable |
| received_at | TIMESTAMPTZ | Not null |
| processed_at | TIMESTAMPTZ | Nullable |

Proposed processing states:

- PROCESSED
- IGNORED
- REJECTED

Transient processing failures must not be permanently recorded as successful processing.

Do not persist sensitive raw payment payloads unnecessarily.

### 9.13 `dispatch_jobs`

| Column | Type | Constraint |
|---|---|---|
| id | UUID | Primary key |
| order_id | UUID | Unique FK to orders |
| status | VARCHAR(30) | Not null |
| attempt_count | INTEGER | Non-negative |
| next_attempt_at | TIMESTAMPTZ | Nullable |
| last_attempt_at | TIMESTAMPTZ | Nullable |
| last_failure_reason | VARCHAR(100) | Nullable |
| lease_until | TIMESTAMPTZ | Nullable |
| lease_token | UUID | Nullable |
| created_at | TIMESTAMPTZ | Not null |
| updated_at | TIMESTAMPTZ | Not null |

Proposed internal states:

- PENDING
- PROCESSING
- WAITING_FOR_RIDER
- OFFER_PENDING
- ASSIGNED
- CANCELLED
- COMPLETED

The job record is the durable dispatch workflow state.

Redis messages notify workers that processing is required.

They are not the only record of unfinished dispatch work.

### 9.14 `rider_offers`

| Column | Type | Constraint |
|---|---|---|
| id | UUID | Primary key |
| order_id | UUID | FK to orders |
| rider_id | UUID | FK to riders |
| dispatch_job_id | UUID | FK to dispatch_jobs |
| attempt_number | INTEGER | Greater than zero |
| status | VARCHAR(30) | Not null |
| distance_meters | DOUBLE PRECISION | Non-negative |
| created_at | TIMESTAMPTZ | Not null |
| expires_at | TIMESTAMPTZ | After created_at |
| responded_at | TIMESTAMPTZ | Nullable |

Constraints:

```sql
UNIQUE (dispatch_job_id, attempt_number);

CREATE UNIQUE INDEX uq_pending_offer_per_order
ON rider_offers (order_id)
WHERE status = 'PENDING';
```

The partial unique index supports the proposed sequential-offer strategy.

An expired offer may still have stored status PENDING until timeout processing runs.

Acceptance must independently verify its actual expiration time.

### 9.15 `rider_assignments`

| Column | Type | Constraint |
|---|---|---|
| id | UUID | Primary key |
| order_id | UUID | FK to orders |
| rider_id | UUID | FK to riders |
| offer_id | UUID | Unique FK to rider_offers |
| status | VARCHAR(30) | Not null |
| assigned_at | TIMESTAMPTZ | Not null |
| ended_at | TIMESTAMPTZ | Nullable |
| termination_reason | VARCHAR(100) | Nullable |

Assignment states:

- ACTIVE
- COMPLETED
- CANCELLED

Mandatory database protection:

```sql
CREATE UNIQUE INDEX uq_active_assignment_per_order
ON rider_assignments (order_id)
WHERE status = 'ACTIVE';
```

This constraint is a final database-level safeguard against double assignment.

It must exist even when application-level locking already protects the operation.

### 9.16 `outbox_events`

| Column | Type | Constraint |
|---|---|---|
| id | UUID | Primary key |
| aggregate_type | VARCHAR(80) | Not null |
| aggregate_id | UUID | Not null |
| event_type | VARCHAR(100) | Not null |
| payload | JSONB | Not null |
| status | VARCHAR(30) | Not null |
| attempts | INTEGER | Non-negative |
| available_at | TIMESTAMPTZ | Not null |
| created_at | TIMESTAMPTZ | Not null |
| published_at | TIMESTAMPTZ | Nullable |
| lease_until | TIMESTAMPTZ | Nullable |
| lease_token | UUID | Nullable |
| last_error | VARCHAR(500) | Nullable |

Proposed states:

- PENDING
- PROCESSING
- PUBLISHED
- FAILED

FAILED events must remain observable and recoverable through approved operational procedures.

Do not silently delete unpublished business events.

---

## 10. Database Indexing

Create indexes according to actual access patterns.

| Table | Index |
|---|---|
| users | Unique normalized email |
| customers | Unique user_id |
| restaurants | Unique user_id |
| riders | Unique user_id |
| orders | customer_id, created_at DESC |
| orders | restaurant_id, status, created_at |
| orders | status, created_at |
| order_status_history | order_id, occurred_at |
| idempotency_keys | Unique customer_id, operation, idempotency_key |
| payments | Unique order_id |
| payment_events | Unique external_event_id |
| dispatch_jobs | status, next_attempt_at |
| dispatch_jobs | status, lease_until |
| rider_offers | rider_id, status, expires_at |
| rider_offers | order_id, created_at |
| rider_offers | status, expires_at |
| rider_assignments | rider_id, status |
| rider_assignments | Partial unique active order_id |
| outbox_events | status, available_at |
| outbox_events | status, lease_until |

Avoid redundant indexes already covered by primary keys or unique constraints.

PostgreSQL does not automatically index every foreign key.

Verify query plans for dispatch, offer retrieval, order listings, and recovery scans.

Use bounded result sets for operational queries.

---

## 11. Transaction and Concurrency Architecture

### 11.1 Isolation Level

Use PostgreSQL READ COMMITTED isolation as the baseline.

Protect critical operations through:

- Pessimistic row locking.
- Database uniqueness constraints.
- Conditional updates.
- Atomic transactions.
- Idempotent processing.

Do not globally enable SERIALIZABLE isolation without a demonstrated requirement.

### 11.2 Transaction Ownership

Application services own transaction boundaries.

Controllers must not manage database transactions.

Use `@Transactional` on externally invoked service methods where appropriate.

Avoid relying on Spring proxy interception for self-invoked transactional methods.

Do not hold database transactions open while:

- Waiting for rider acceptance.
- Calling external AI providers.
- Waiting for Redis messages.
- Streaming SSE responses.
- Sleeping for retry delays.
- Performing unnecessary network operations.

### 11.3 Canonical Lock Ordering

For operations touching multiple business entities, acquire locks in this order:

```text
1. Order
2. Rider rows, ordered by identifier if multiple
3. Dispatch job
4. Rider offer
5. Rider assignment
6. Payment or associated records when required
```

Not every operation requires every lock.

Operations that acquire only one entity lock must not subsequently acquire an earlier lock category.

Idempotency key acquisition occurs before creating a new order and must not introduce reverse dependencies into existing-order workflows.

Payment event deduplication must use conflict-safe insertion and consistent order locking.

Any operation requiring a different lock order must be explicitly reviewed and documented before implementation.

### 11.4 Offer Acceptance Transaction

```mermaid
sequenceDiagram
    participant R as Rider
    participant API as REST API
    participant S as Dispatch Service
    participant DB as PostgreSQL
    participant O as Outbox

    R->>API: Accept offer
    API->>S: Authenticated rider and offer ID
    S->>DB: Read offer references
    S->>DB: Lock order
    S->>DB: Lock rider
    S->>DB: Lock dispatch job
    S->>DB: Lock offer
    S->>DB: Revalidate current state
    alt Offer valid and capacity available
        S->>DB: Create active assignment
        S->>DB: Increment rider capacity usage
        S->>DB: Mark offer accepted
        S->>DB: Mark dispatch assigned
        S->>O: Persist assignment event
        S->>DB: Commit transaction
        S-->>API: Assignment result
        API-->>R: Success
    else Invalid or expired offer
        S->>DB: Rollback or commit approved invalidation
        S-->>API: Business conflict
        API-->>R: Contract-compliant error
    end
```

Required validation after acquiring locks:

- Order remains dispatch-eligible.
- Offer belongs to the authenticated rider.
- Offer remains PENDING.
- Current authoritative time precedes expiration.
- Rider remains enabled and available.
- Rider location satisfies freshness requirements.
- Rider has available capacity.
- No active assignment already exists for the order.

Use a fresh time reading after lock acquisition.

Do not use a transaction-start timestamp to determine expiration after a long lock wait.

Redis location freshness may be checked through a bounded operation immediately before final acceptance validation.

If freshness cannot be established because Redis is unavailable, fail closed for new assignments.

Do not treat stale cached eligibility as authoritative.

### 11.5 Capacity Protection

The capacity increment must occur while the rider row is locked.

A defensive conditional update may additionally enforce:

```sql
UPDATE riders
SET active_assignments = active_assignments + 1
WHERE id = :rider_id
  AND active_assignments < capacity;
```

The affected row count must equal one.

If the update fails, the assignment transaction must not commit.

Do not create assignments in one transaction and update capacity in another.

### 11.6 Assignment Termination

Delivery completion and eligible cancellation must:

1. Lock the order.
2. Lock the associated rider when an active assignment exists.
3. Lock affected dispatch, offer, and assignment records in canonical order.
4. Revalidate the requested transition.
5. Update the order state.
6. Terminate the active assignment.
7. Decrement rider capacity exactly once.
8. Invalidate outstanding offers where applicable.
9. Persist lifecycle and outbox events.
10. Commit atomically.

Repeated termination requests must not decrement capacity again.

### 11.7 Deadlock and Lock Timeout Handling

Use bounded database lock and statement timeouts.

Retry only operations that are safe to repeat.

Retries must:

- Start a new transaction.
- Use bounded attempts.
- Apply short randomized backoff where appropriate.
- Preserve the original operation identity.
- Revalidate current business state.

Do not blindly retry arbitrary database exceptions.

---

## 12. Order Lifecycle Architecture

### 12.1 State Machine

```mermaid
stateDiagram-v2
    [*] --> PLACED
    PLACED --> ACCEPTED: Verified payment and restaurant acceptance
    ACCEPTED --> READY: Restaurant preparation complete
    READY --> PICKED_UP: Assigned rider pickup
    PICKED_UP --> DELIVERED: Assigned rider delivery
    PLACED --> CANCELLED: Authorized cancellation
    ACCEPTED --> CANCELLED: Authorized cancellation
    DELIVERED --> [*]
    CANCELLED --> [*]
```

Cancellation transitions follow the approved rules in REQUIREMENTS.md.

Implement transition validation in one authoritative domain policy.

Do not duplicate transition matrices across controllers and services.

### 12.2 Order Creation Workflow

```mermaid
sequenceDiagram
    participant C as Customer
    participant API as Order API
    participant S as Order Service
    participant DB as PostgreSQL

    C->>API: Create order + Idempotency-Key
    API->>S: Validated request
    S->>S: Normalize payload and compute hash
    S->>DB: Claim idempotency key
    alt Existing equivalent request
        DB-->>S: Stored successful response
        S-->>C: Original response
    else Existing conflicting request
        S-->>C: Conflict
    else New request
        S->>DB: Validate restaurant
        S->>DB: Persist order and initial history
        S->>DB: Persist idempotency response
        S->>DB: Persist outbox event
        S->>DB: Commit
        S-->>C: Created order
    end
```

### 12.3 Idempotency Implementation

Use a canonical request representation and SHA-256 hash.

Normalization must account for:

- Stable field ordering.
- Monetary decimal equivalence.
- Approved optional field defaults.
- Equivalent JSON formatting.

Do not include generated identifiers or server timestamps in the request hash.

Use PostgreSQL conflict-safe insertion to claim the key.

Concurrent requests must wait for or safely resolve the winning transaction.

Do not catch a uniqueness violation and continue using a transaction that PostgreSQL has already marked failed.

If the original transaction rolls back, a subsequent request must be able to claim the key.

---

## 13. Redis Architecture

### 13.1 Responsibilities

Redis is used for:

- Geospatial rider discovery.
- Latest rider location.
- Location freshness.
- Dispatch message delivery.
- Tracking event distribution.
- Optional rate limiting.
- Optional short-lived operational projections.

Do not store the only authoritative copy of orders, payments, or assignments in Redis.

### 13.2 Key Naming

Use environment-specific namespaces.

Proposed prefix:

```text
acciora:{environment}:
```

| Key suffix | Type | Purpose |
|---|---|---|
| geo:riders | GEO sorted set | Rider coordinates |
| rider:{id}:location | Hash | Latest coordinates and timestamp |
| rider:{id}:fresh | String with TTL | Freshness marker |
| riders:last-seen | Sorted set | Offline cleanup |
| stream:dispatch | Stream | Dispatch messages |
| stream:dispatch:dead | Stream | Failed message diagnostics |
| channel:tracking | Pub/Sub channel | Tracking notifications |
| rate:{scope}:{identity} | Counter or script-managed key | Optional rate limiting |

Use explicit serialization.

Do not use Java native object serialization for Redis values.

### 13.3 Rider Location Update

An accepted location update must atomically update the relevant Redis representations:

- GEO coordinates.
- Latest location payload.
- Server receipt timestamp.
- Freshness marker.
- Last-seen sorted set.

Use a Lua script or another approved atomic Redis mechanism.

For Redis Cluster deployments, multi-key atomic operations must use compatible hash slots.

The initial deployment assumes a single logical Redis primary.

### 13.4 Redis GEO Coordinate Limitation

Redis GEO supports a narrower latitude range than ordinary geographical coordinates:

```text
Approximately -85.05112878 to +85.05112878 degrees.
```

The API must still follow its approved coordinate contract.

For valid geographical coordinates outside Redis GEO's supported range:

- Preserve valid latest location information.
- Exclude the rider from unsupported GEO indexing.
- Return consistent documented behavior.
- Do not silently clamp coordinates to a different physical location.

This limitation must be covered by integration tests.

### 13.5 Freshness Management

The freshness marker expires according to the approved offline threshold.

Candidate discovery must independently verify freshness.

Do not assume a rider is online merely because their identifier remains in the GEO index.

A periodic cleanup process removes stale GEO members using the last-seen index.

Cleanup must recheck the latest update before removing a rider to avoid deleting a newly refreshed location.

Do not use Redis `KEYS` for routine rider discovery or cleanup.

### 13.6 Redis Failure Behavior

| Failure | Required behavior |
|---|---|
| Location write fails | Return controlled temporary failure |
| GEO search fails | Defer dispatch and retry |
| Freshness cannot be established | Do not authorize new assignment |
| Stream publishing fails | Preserve unpublished outbox event |
| Stream consumer fails | Recover pending messages |
| Pub/Sub notification is lost | Recover through authoritative snapshot |
| Redis restarts | Riders restore location through new updates |

Existing durable assignments must remain intact during Redis outages.

---

## 14. Transactional Outbox Architecture

### 14.1 Purpose

PostgreSQL transactions and Redis operations do not share a single atomic transaction.

Publishing a Redis event immediately after a database update can lose the event if the process crashes between the two operations.

Use the transactional outbox to bridge this reliability gap.

### 14.2 Workflow

```mermaid
flowchart LR
    S[Business Service] --> TX[Database Transaction]
    TX --> B[(Business Tables)]
    TX --> O[(Outbox Events)]
    O --> P[Outbox Publisher]
    P --> Q[Redis Streams]
    P --> N[Redis Pub/Sub]
    P --> U[Mark Event Published]
    Q --> W[Dispatch Consumer]
    N --> T[Tracking Service]
```

Business state and the associated outbox event must commit together.

The publisher processes committed outbox events asynchronously.

### 14.3 Publisher Processing

1. Select a bounded batch of eligible unpublished events.
2. Claim records using short database transactions and row locks.
3. Use `FOR UPDATE SKIP LOCKED` where appropriate.
4. Assign a lease token and expiration.
5. Commit the claim transaction.
6. Publish to the appropriate Redis destination.
7. Mark the event published in a separate short transaction.
8. Verify the lease token before updating publication state.
9. Recover expired claims after worker failure.

Do not hold database locks while waiting for Redis publication.

### 14.4 Delivery Semantics

The outbox provides at-least-once publication.

A crash after publication but before marking the event published may cause duplicate delivery.

Consumers must therefore be idempotent.

Do not claim exactly-once messaging.

### 14.5 Event Envelope

```json
{
  "event_id": "uuid",
  "event_type": "ORDER_ACCEPTED",
  "aggregate_type": "ORDER",
  "aggregate_id": "uuid",
  "aggregate_version": 3,
  "occurred_at": "UTC timestamp",
  "schema_version": 1,
  "payload": {}
}
```

Include only information necessary for downstream processing.

Consumers should retrieve authoritative current state when event payload information may be stale.

### 14.6 Event Types

| Event | Destination |
|---|---|
| ORDER_CREATED | Tracking |
| PAYMENT_CONFIRMED | Tracking |
| ORDER_ACCEPTED | Dispatch and tracking |
| ORDER_READY | Tracking and dispatch wake-up if needed |
| DISPATCH_REQUESTED | Dispatch |
| OFFER_CREATED | Optional operational notification |
| OFFER_EXPIRED | Dispatch and operations |
| RIDER_ASSIGNED | Tracking |
| ORDER_PICKED_UP | Tracking |
| ORDER_DELIVERED | Tracking |
| ORDER_CANCELLED | Tracking and dispatch cleanup |
| RIDER_CAPACITY_RELEASED | Dispatch wake-up where useful |

When an event requires multiple destinations, either track destination-specific publication or safely repeat all publications.

Duplicate publication must remain harmless.

### 14.7 Outbox Defaults

Proposed initial configuration:

| Property | Default |
|---|---|
| Poll interval | 250 ms |
| Batch size | 100 |
| Claim lease | 30 seconds |
| Initial retry delay | 1 second |
| Maximum retry delay | 60 seconds |
| Failure escalation threshold | 10 attempts |

Escalated events must remain recoverable.

Critical dispatch recovery must not depend exclusively on successful outbox publication.

---

## 15. Asynchronous Dispatch Architecture

### 15.1 Redis Streams

Use a consumer group for dispatch processing.

Each application worker must have a unique consumer identity.

A dispatch message should contain:

```json
{
  "event_id": "uuid",
  "order_id": "uuid",
  "dispatch_job_id": "uuid",
  "event_type": "DISPATCH_REQUESTED"
}
```

The message is a processing signal, not an authoritative assignment instruction.

### 15.2 Dispatch Trigger

The proposed trigger is successful restaurant acceptance of a paid order.

Within the acceptance transaction:

- Persist the ACCEPTED order state.
- Create or activate its dispatch job.
- Persist the dispatch outbox event.

The HTTP request returns after its database transaction completes.

Rider discovery occurs in the asynchronous worker.

### 15.3 Dispatch Workflow

```mermaid
flowchart TD
    START[Receive dispatch message] --> CLAIM[Claim eligible job]
    CLAIM --> CHECK{Order eligible?}
    CHECK -- No --> STOP[Stop or finalize job]
    CHECK -- Yes --> EXIST{Active assignment or valid offer?}
    EXIST -- Yes --> SKIP[No duplicate processing]
    EXIST -- No --> GEO[Search nearby riders]
    GEO --> FILTER[Filter eligible candidates]
    FILTER --> FOUND{Candidate available?}
    FOUND -- No --> WAIT[Persist waiting state and retry time]
    FOUND -- Yes --> LOCK[Lock and revalidate order and candidate]
    LOCK --> VALID{Still eligible?}
    VALID -- No --> FILTER
    VALID -- Yes --> OFFER[Persist 30-second offer]
    OFFER --> PENDING[Mark job OFFER_PENDING]
    PENDING --> END[Acknowledge message]
    WAIT --> END
    STOP --> END
    SKIP --> END
```

### 15.4 Candidate Selection Algorithm

Baseline algorithm:

```text
Input:
    order pickup coordinates
    configured search radius
    current dispatch attempt

1. Query Redis GEO for nearby rider identifiers.
2. Retrieve freshness and latest location metadata.
3. Exclude offline riders.
4. Retrieve durable rider eligibility and capacity.
5. Exclude disabled or unavailable riders.
6. Exclude riders without available capacity.
7. Exclude riders already attempted in the current cycle.
8. Sort by distance, then stable rider identifier.
9. Select the nearest eligible candidate.
10. Revalidate candidate and order inside a transaction.
11. Create an offer if all conditions remain valid.
12. Otherwise continue with the next eligible candidate.
```

Candidate selection must use bounded queries and avoid per-rider database queries.

Use batched database retrieval for candidate metadata.

The GEO result limit must not cause the worker to conclude that no eligible rider exists when eligible candidates remain within the radius.

Expand the candidate batch progressively where necessary.

### 15.5 Offer Reservation Policy

The proposed baseline does not consume confirmed assignment capacity when an offer is created.

Capacity is consumed only after successful offer acceptance.

A rider may receive offers for multiple orders.

Concurrent acceptance must enforce the configured capacity.

When a rider reaches capacity, remaining pending offers may be invalidated asynchronously.

They must still be rejected synchronously if acceptance is attempted before invalidation completes.

This design avoids complex capacity reservation accounting.

### 15.6 Job Claiming

Use durable job state and a bounded processing lease.

A worker must atomically claim an eligible job.

A job claim must include:

- Current processing status.
- Unique lease token.
- Lease expiration.
- Updated attempt information.

A worker whose lease expired must not overwrite a newer worker's processing result.

Validate the lease token during final job updates.

### 15.7 Offer Expiration

Do not create one sleeping thread or timer per offer.

Use a scheduled expiration processor that queries due offers.

```mermaid
sequenceDiagram
    participant S as Expiration Scheduler
    participant DB as PostgreSQL
    participant O as Outbox
    participant W as Dispatch Worker

    S->>DB: Find due pending offers
    S->>DB: Lock order and related records
    S->>DB: Revalidate offer expiration
    alt Offer still pending and expired
        S->>DB: Mark offer expired
        S->>DB: Schedule next dispatch attempt
        S->>O: Persist dispatch event
        S->>DB: Commit
        O->>W: Notify next attempt
    else Already accepted or invalidated
        S->>DB: No duplicate action
    end
```

The expiration processor must follow canonical lock ordering.

Do not lock an offer first and then acquire the order lock.

Find candidate identifiers before entering the final transaction.

### 15.8 Retry Policy

Proposed defaults:

| Condition | Behavior |
|---|---|
| Offer expires | Immediately attempt next eligible rider |
| Candidate becomes ineligible | Continue candidate selection |
| No eligible rider | Retry after bounded backoff |
| Temporary Redis failure | Retry with bounded backoff |
| Temporary database failure | Retry safe operation |
| Order already assigned | Stop assignment processing |
| Order cancelled | Cancel dispatch workflow |
| Order delivered | Finalize dispatch workflow |

Proposed no-rider backoff:

```text
2 seconds → 5 seconds → 10 seconds → 20 seconds → 30 seconds
```

Cap repeated retries at 30 seconds while the order remains eligible.

After exhausting current candidates, begin a new candidate cycle after the retry delay.

Do not permanently exclude a rider merely because they previously ignored an offer.

Do not continuously retry the same unavailable rider without a cooldown.

### 15.9 Message Acknowledgment

Acknowledge a Redis Stream message only after the corresponding durable processing result is committed.

If processing fails before durable completion:

- Do not acknowledge successful processing.
- Allow recovery through pending-message handling.
- Preserve enough diagnostic information.

Use pending-entry recovery, such as `XAUTOCLAIM`, where supported.

A poison message must not block the entire consumer group.

### 15.10 Recovery Scheduler

A periodic recovery scheduler must identify:

- Due PENDING jobs.
- Due WAITING_FOR_RIDER jobs.
- Expired PROCESSING leases.
- Expired offers.
- Inconsistent recoverable job states.

It may create a new dispatch processing signal when required.

The recovery scheduler is a safety mechanism against lost notifications.

It must not create duplicate assignments or actionable offers.

---

## 16. Payment Processing Architecture

### 16.1 Payment Sequence

```mermaid
sequenceDiagram
    participant P as Payment Provider
    participant API as Webhook Controller
    participant V as Signature Verifier
    participant S as Payment Service
    participant DB as PostgreSQL

    P->>API: Raw body + X-Signature
    API->>V: Verify raw bytes and timestamp
    alt Invalid signature
        V-->>API: Reject
        API-->>P: Error
    else Valid signature
        API->>S: Parsed verified event
        S->>DB: Lock referenced order
        S->>DB: Claim external event ID
        alt Duplicate equivalent event
            S-->>P: Idempotent acknowledgment
        else New valid payment
            S->>DB: Validate expected amount
            S->>DB: Persist payment
            S->>DB: Update payment status
            S->>DB: Persist outbox event
            S->>DB: Commit
            S-->>P: Success
        end
    end
```

### 16.2 Signature Verification

Use the original raw request bytes.

Construct the signed message from:

```text
timestamp + "." + raw request body
```

Use HMAC-SHA256 with the configured signing secret.

Compare decoded signature bytes using a constant-time comparison mechanism.

Reject malformed or ambiguous signature headers.

Do not log signing secrets or complete signature headers.

### 16.3 Atomic Payment Processing

The following operations must be atomic for a successful new payment:

- External event deduplication.
- Order amount validation.
- Payment record creation.
- Order payment status update.
- Payment event completion.
- Outbox event creation.

Payment processing must not directly transition the order to ACCEPTED.

Concurrent payment and cancellation operations must follow the approved order-locking strategy.

A late payment must never reopen a cancelled order.

---

## 17. Real-Time Tracking Architecture

### 17.1 Transport

Use Spring MVC Server-Sent Events.

The required endpoint is defined in API_CONTRACT.md.

SSE is appropriate because delivery tracking primarily requires server-to-client communication.

Rider location submissions and order modifications continue using REST.

### 17.2 Tracking Distribution

```mermaid
flowchart LR
    DB[(PostgreSQL)] --> OUT[Outbox Publisher]
    OUT --> PUB[Redis Pub/Sub]
    LOC[Rider Location Service] --> PUB
    PUB --> T1[Tracking Instance A]
    PUB --> T2[Tracking Instance B]
    T1 --> C1[Connected Clients]
    T2 --> C2[Connected Clients]
    DB --> SNAP[Snapshot Service]
    REDIS[(Redis Location)] --> SNAP
    SNAP --> T1
    SNAP --> T2
```

Each application instance manages its own connected SSE clients.

Redis Pub/Sub distributes tracking notifications across instances.

Pub/Sub is not a durable replay mechanism.

Authoritative snapshots provide recovery after missed notifications.

### 17.3 Connection Lifecycle

On connection:

1. Authenticate the caller.
2. Authorize access to the requested order.
3. Register a bounded local subscription.
4. Obtain an authoritative tracking snapshot.
5. Send the initial snapshot.
6. Deliver subsequent authorized updates.
7. Send periodic heartbeat events.
8. Remove subscriptions on completion, timeout, or error.

Register the subscription and coordinate snapshot initialization so events occurring during connection setup are not silently lost.

Buffer or coalesce notifications until the initial snapshot is sent.

### 17.4 Event Consistency

Use separate ordering information for:

- Durable order state: order version.
- Rider location: location sequence or server timestamp.
- SSE transport: event identifier.

A location update must not overwrite a newer order lifecycle state.

A repeated event must not regress the frontend.

When receiving a notification, the tracking service may rebuild the current snapshot from authoritative state.

Do not promise durable event replay unless it is actually implemented.

### 17.5 Authentication Compatibility

The tracking endpoint must accept the required authenticated evaluation requests.

For the browser frontend, use an authenticated fetch-based SSE client when bearer headers are required.

Do not place reusable JWT access tokens in query parameters.

Existing subscriptions must be closed or reauthorized when authentication expires or resource access is revoked.

### 17.6 Resource Management

Proposed defaults:

| Setting | Value |
|---|---|
| Heartbeat interval | 15 seconds |
| Connection timeout | 5 minutes |
| Reconnection delay | 1–10 seconds with backoff |
| Subscriber buffer | Bounded |
| Slow client handling | Coalesce updates or disconnect |

Do not allocate an unbounded thread or queue per rider location event.

Do not hold a database transaction open for the lifetime of an SSE connection.

Terminal order events must be delivered before appropriate connection cleanup.

---

## 18. ETA Calculation

### 18.1 Baseline Strategy

Use deterministic geographical estimation.

The initial implementation does not require a paid routing API.

Use the Haversine formula to calculate straight-line distance between geographical coordinates.

```text
road_distance_km = haversine_distance_km × road_factor

travel_minutes = road_distance_km / average_speed_kmh × 60
```

Proposed configuration:

| Parameter | Default |
|---|---|
| Earth radius | 6371 km |
| Road distance factor | 1.25 |
| Average rider speed | 25 km/h |
| Default preparation duration | 15 minutes |
| Pickup handling buffer | 2 minutes |

These are configurable estimation assumptions, not measured traffic conditions.

### 18.2 Stage-Aware ETA

Before pickup:

```text
ETA =
    max(time_to_restaurant, remaining_preparation_time)
    + pickup_handling_buffer
    + restaurant_to_customer_travel_time
```

After pickup:

```text
ETA = rider_to_customer_travel_time
```

Using the maximum of pickup travel and preparation time avoids double-counting work that occurs concurrently.

### 18.3 ETA Availability

| Condition | Behavior |
|---|---|
| No assigned rider | Unavailable or approved provisional estimate |
| Rider location missing | Unavailable |
| Rider location stale | Stale or unavailable |
| Order delivered | Zero remaining duration |
| Order cancelled | Unavailable |

Return estimation metadata where appropriate:

- Estimated arrival timestamp.
- Remaining duration.
- Calculation timestamp.
- Availability or confidence indicator.
- Estimation method.

Do not present approximate distance as actual road-routing information.

### 18.4 Delay Baseline

Maintain a stable expected delivery baseline when required for delay classification.

Do not continually move the original expected arrival forward and then use the moving value to determine whether the order is late.

The baseline may be persisted on the order or in an approved delivery-estimate record.

The current ETA and original expected arrival serve different purposes.

---

## 19. AI Support Architecture

### 19.1 Integration Model

Use Spring AI with the approved external model provider.

The AI model is responsible for natural-language interpretation and response generation.

Deterministic application services remain responsible for:

- Authorization.
- Order state.
- Payment state.
- Assignment state.
- ETA calculations.
- Delay classification.

### 19.2 AI Request Flow

```mermaid
sequenceDiagram
    participant U as User
    participant API as Support API
    participant S as Support Service
    participant AI as AI Model
    participant T as Authorized Tools
    participant D as Domain Services

    U->>API: Natural-language question
    API->>S: Authenticated request
    S->>S: Resolve authorized context
    S->>AI: Instructions and available tools
    AI->>T: Request order information
    T->>D: Validate ownership and retrieve data
    D-->>T: Verified facts
    T-->>AI: Structured tool result
    AI->>T: Request delay or ETA information
    T->>D: Calculate deterministic result
    D-->>AI: Verified operational information
    AI-->>S: Grounded answer
    S-->>U: Answer and available supporting data
```

### 19.3 Approved Tools

| Tool | Responsibility |
|---|---|
| getOrderDetails | Authorized order state and timestamps |
| getPaymentStatus | Verified payment information |
| getDispatchStatus | Current assignment workflow |
| getRiderTracking | Permitted rider location and freshness |
| getDeliveryEstimate | Current deterministic ETA |
| getDelayClassification | Deterministic delay reasons |
| listDelayedOrders | Authorized administrator-only operational query |

Tools must return structured DTOs.

Do not expose JPA entities directly to the model.

### 19.4 Security Context

Tool authorization must use the authenticated request context.

Do not trust identity arguments generated by the model.

Propagate a narrowly scoped, immutable authorization context explicitly when tool execution crosses thread boundaries.

Do not assume a thread-local security context will automatically remain available in asynchronous model callbacks.

### 19.5 Delay Classification

Implement a deterministic delay classification service.

It evaluates:

- Payment confirmation.
- Restaurant acceptance timing.
- Preparation timing.
- Dispatch waiting time.
- Rider availability.
- Pickup timing.
- Rider location freshness.
- Expected delivery baseline.

Thresholds and categories originate from REQUIREMENTS.md.

The service returns:

- Primary classification.
- Supporting classifications.
- Relevant factual evidence.
- Evaluation timestamp.

The model explains these results but must not override them.

### 19.6 AI Failure Management

Proposed operational limits:

| Property | Default |
|---|---|
| Maximum question length | 2,000 characters |
| Maximum tool invocations | 6 |
| Provider request timeout | 20 seconds |
| Maximum provider retries | 1 for safe transient failures |

Bound the total request duration and model tool-call loop.

Do not retry indefinitely.

If the model provider fails, return an explicitly identified deterministic fallback or a controlled service error.

Never label fallback output as successful model-generated reasoning.

---

## 20. Infrastructure and Deployment Topology

```mermaid
flowchart TD
    U[Browser and Evaluator] --> F[Frontend Hosting]
    U --> B[Spring Boot Hosting]
    F --> B
    B --> PG[(Managed PostgreSQL)]
    B --> RD[(Managed Redis)]
    B --> AI[External AI Provider]
    GH[GitHub Actions] --> B
    GH --> F
```

Deployment topology recorded on 2026-12-27 (not a current-health assertion):

| Component | Hosting |
|---|---|
| Frontend | Vercel |
| Primary backend and workers | Altare native sandbox |
| Standby backend | Render, manual rollback |
| PostgreSQL | Neon |
| Redis | Co-located with the Altare backend |
| AI | Approved model provider |

See the [Altare guide](../deployment/altare/README.md) for deployment boundaries, the standby verification status, and operational safety.

Redis must support GEO, Streams, Pub/Sub, Lua, and the required connection limits.

Backend hosting must support persistent background processing and long-lived SSE connections.

Free-tier sleeping behavior and resource limits must be assessed before evaluation.

### 20.1 Local Development

Docker Compose provides PostgreSQL and Redis.

The backend and frontend may run natively during development.

Containerized application builds must remain available for deployment and reproducibility.

### 20.2 Configuration Separation

Use separate configuration for:

- Local development.
- Automated tests.
- Deployed evaluation environment.

Tests must not connect to deployed production or evaluation databases.

Do not expose infrastructure credentials to the frontend.

---

## 21. Observability and Operational Monitoring

Use Spring Boot Actuator and Micrometer where appropriate.

Expose approved health and operational information without revealing secrets.

Recommended metrics:

| Metric | Purpose |
|---|---|
| orders_created_total | Order throughput |
| order_transition_failures_total | Lifecycle conflicts |
| dispatch_jobs_pending | Dispatch backlog |
| dispatch_attempts_total | Worker activity |
| dispatch_assignment_duration | Assignment latency |
| rider_offers_created_total | Offer volume |
| rider_offers_expired_total | Timeout behavior |
| rider_offer_accept_conflicts_total | Acceptance conflicts |
| riders_online | Rider availability |
| active_assignments | Current workload |
| payment_events_processed_total | Payment activity |
| payment_duplicates_total | Duplicate event handling |
| outbox_pending | Publication backlog |
| outbox_oldest_event_age | Publication health |
| sse_connections_active | Tracking resources |
| ai_requests_total | AI usage |
| ai_request_duration | Provider latency |
| ai_failures_total | AI reliability |

Use low-cardinality metric labels.

Do not use order IDs, rider IDs, or customer IDs as metric labels.

Structured logs may include correlation identifiers where appropriate.

### 21.1 Integrity Diagnostics

Provide internal verification queries or simulator diagnostics for:

- Orders with multiple active assignments.
- Riders exceeding capacity.
- Rider counter versus active assignment count mismatch.
- Terminal orders with active assignments.
- Expired pending offers.
- Stuck dispatch jobs.
- Unpublished outbox events.

Do not automatically repair business data through unapproved background scripts.

---

## 22. Failure Handling Matrix

| Failure | Architectural response |
|---|---|
| Duplicate order request | Durable idempotency record |
| Duplicate payment event | Unique event identifier and atomic processing |
| Concurrent offer acceptance | Row locks and database constraints |
| Capacity exhausted | Conditional capacity update and conflict |
| Offer accepted after expiration | Fresh authoritative time validation |
| Worker crashes before commit | Transaction rollback and message recovery |
| Worker crashes after commit | Idempotent replay |
| Publisher crashes after publication | Duplicate-safe event handling |
| Redis unavailable | Defer dispatch and preserve durable state |
| Database unavailable | Controlled failure without false success |
| Rider becomes offline | Exclude new assignment and mark tracking stale |
| SSE disconnects | Reconnect and obtain authoritative snapshot |
| AI provider unavailable | Explicit fallback or controlled failure |
| Application restarts | Recover jobs, outbox events and pending messages |
| Database deadlock | Bounded safe transaction retry |

---

## 23. Proposed Runtime Configuration

Exact environment variable names belong to ENGINEERING.md.

| Setting | Proposed default |
|---|---|
| Dispatch radius | 5 km |
| Rider offline threshold | 60 seconds |
| Rider location interval | 5 seconds |
| Offer lifetime | 30 seconds |
| Dispatch worker concurrency | 4 |
| Dispatch stream read batch | 20 |
| Dispatch job lease | 30 seconds |
| Offer expiration scan | 500 ms |
| Dispatch recovery scan | 2 seconds |
| Maximum no-rider retry delay | 30 seconds |
| Outbox poll interval | 250 ms |
| Outbox batch size | 100 |
| Outbox lease | 30 seconds |
| SSE heartbeat | 15 seconds |
| SSE timeout | 5 minutes |
| Webhook timestamp tolerance | 300 seconds |
| Database connection pool | 15 connections by default (`DB_POOL_MAX_SIZE`) |
| AI provider timeout | 20 seconds |

These are starting configurations.

Tune them using actual load testing and deployment resource limits.

Do not treat them as experimentally validated performance settings.

---

## 24. Architecture Verification

Architecture-related implementation must be verified through the corresponding tests in TESTING.md.

Critical verification areas:

- Module dependency boundaries.
- Database migration correctness.
- Unique active assignment constraint.
- Rider capacity constraint.
- Atomic order creation and idempotency.
- Atomic payment processing.
- Concurrent offer acceptance.
- Expiration during lock contention.
- Cancellation racing with assignment.
- Assignment termination and capacity release.
- Duplicate dispatch processing.
- Worker lease recovery.
- Outbox publication recovery.
- Redis location freshness.
- GEO candidate filtering.
- SSE snapshot consistency.
- ETA stage calculations.
- AI tool authorization.
- Real infrastructure failure behavior.

Use architecture tests where they provide meaningful protection against forbidden module dependencies.

Do not introduce extensive architecture-testing infrastructure solely for stylistic enforcement.

---

## 25. Architecture Decisions

| ID | Decision | Rationale |
|---|---|---|
| ADR-001 | Modular monolith | Lower operational complexity |
| ADR-002 | PostgreSQL authoritative state | Transactional consistency |
| ADR-003 | Redis GEO | Efficient nearby rider discovery |
| ADR-004 | Redis Streams | Lightweight asynchronous processing |
| ADR-005 | Transactional outbox | Reliable database-to-message publication |
| ADR-006 | Pessimistic locking | Predictable critical concurrency control |
| ADR-007 | Partial unique assignment index | Database-level double-assignment protection |
| ADR-008 | Transactional rider capacity counter | Efficient atomic capacity enforcement |
| ADR-009 | SSE | Simple server-to-client tracking |
| ADR-010 | Snapshot-based SSE recovery | Correctness without durable tracking replay |
| ADR-011 | Haversine ETA | Deterministic estimation without routing dependencies |
| ADR-012 | Spring AI tool calling | Genuine grounded AI integration |
| ADR-013 | Durable dispatch jobs | Recovery independent of transient messages |
| ADR-014 | No confirmed capacity reservation at offer creation | Reduced accounting complexity |
| ADR-015 | Sequential offers | Simpler timeout and assignment coordination |
| ADR-016 | Stable delivery expectation baseline | Meaningful delay classification |

Decisions affecting proposed business behavior require consistency with the approved decision register in REQUIREMENTS.md.

Implementation-level changes that preserve these decisions may be made independently.

Material architectural changes require owner approval.

---

## 26. Final Architectural Directive

Acciora must remain a coherent modular monolith with strong transactional guarantees and reliable asynchronous processing.

PostgreSQL protects durable business invariants.

Redis accelerates geospatial discovery and distributes asynchronous processing signals.

The transactional outbox prevents committed business changes from depending on unreliable immediate publication.

Database constraints and canonical lock ordering protect assignment uniqueness and rider capacity.

SSE exposes authoritative tracking state.

Spring AI provides natural-language support through authorized application tools.

Do not sacrifice correctness for implementation convenience, performance claims, or optional features.

Every architectural guarantee must be supported by implementation and verification evidence.

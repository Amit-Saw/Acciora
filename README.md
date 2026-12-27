
# Acciora

### Real-Time Food Delivery Orchestration Platform

![Java](https://img.shields.io/badge/Java-25-orange)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-Backend-6DB33F)
![React](https://img.shields.io/badge/React-Frontend-61DAFB)
![TypeScript](https://img.shields.io/badge/TypeScript-3178C6)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1)
![Redis](https://img.shields.io/badge/Redis-DC382D)
![Docker](https://img.shields.io/badge/Docker-2496ED)
![Spring AI](https://img.shields.io/badge/Spring_AI-Integration-6DB33F)

Acciora is a backend-intensive food delivery orchestration platform designed to manage concurrent orders, asynchronous rider dispatch, real-time delivery tracking, secure payment confirmation, and AI-powered customer support.

The project focuses on the engineering challenges behind modern delivery platforms rather than simply reproducing a food ordering interface.

Its architecture emphasizes transactional consistency, concurrency safety, asynchronous processing, fault recovery, secure API design, and operational transparency.

---

## Table of Contents

- [Overview](#overview)
- [Problem Statement](#problem-statement)
- [Engineering Objectives](#engineering-objectives)
- [Core Features](#core-features)
- [Technology Stack](#technology-stack)
- [System Architecture](#system-architecture)
- [Application Modules](#application-modules)
- [Order Lifecycle](#order-lifecycle)
- [Asynchronous Dispatch](#asynchronous-dispatch)
- [Concurrency and Data Consistency](#concurrency-and-data-consistency)
- [Rider Location Management](#rider-location-management)
- [Real-Time Tracking](#real-time-tracking)
- [ETA Calculation](#eta-calculation)
- [Payment Processing](#payment-processing)
- [AI-Powered Support](#ai-powered-support)
- [Database Design](#database-design)
- [API Reference](#api-reference)
- [Repository Structure](#repository-structure)
- [Getting Started](#getting-started)
- [Environment Configuration](#environment-configuration)
- [Running the Application](#running-the-application)
- [Testing Strategy](#testing-strategy)
- [Simulator and Load Testing](#simulator-and-load-testing)
- [Security](#security)
- [Reliability and Recovery](#reliability-and-recovery)
- [Observability](#observability)
- [CI/CD](#cicd)
- [Deployment](#deployment)
- [Demonstration Guide](#demonstration-guide)
- [Performance and Verification](#performance-and-verification)
- [Engineering Decisions](#engineering-decisions)
- [Known Limitations](#known-limitations)
- [Documentation](#documentation)
- [Development Workflow](#development-workflow)
- [Project Status](#project-status)
- [Acknowledgements](#acknowledgements)

---

## Overview

Acciora coordinates the complete lifecycle of a food delivery order across four application roles:

- Customers.
- Restaurants.
- Delivery riders.
- Administrators.

Customers create orders and track deliveries.

Restaurants accept paid orders and manage preparation.

Riders receive delivery offers, accept assignments, share their location, and complete deliveries.

Administrators monitor operational health, dispatch activity, rider availability, and delayed orders.

A background dispatch system coordinates rider assignments independently of incoming HTTP requests.

PostgreSQL provides authoritative transactional state, while Redis supports geographic queries, frequently updated rider locations, asynchronous messaging, and real-time event distribution.

Spring AI integrates a language model with authorized application tools, enabling customer support responses grounded in actual order information.

### Project Highlights

| Capability | Engineering focus |
|---|---|
| Order management | State machines and durable idempotency |
| Rider dispatch | Background workers and geographic matching |
| Assignment management | Transactional concurrency control |
| Rider tracking | Redis GEO and location freshness |
| Live updates | Server-Sent Events |
| Payment confirmation | HMAC verification and replay protection |
| AI support | Authorized tool calling |
| Reliability | Transactional outbox and worker recovery |
| Testing | TDD and real infrastructure integration |
| Deployment | Containerization and automated quality checks |

---

## Problem Statement

Food delivery platforms operate under continuously changing conditions.

Orders arrive concurrently, restaurants prepare food at different speeds, riders move across geographic locations, and network requests may fail or be retried.

A naive implementation can introduce serious operational problems:

- Duplicate orders caused by repeated requests.
- Multiple riders assigned to the same order.
- Riders receiving assignments beyond their capacity.
- Expired delivery offers being accepted.
- Offline riders receiving new assignments.
- Duplicate payment confirmations.
- Invalid order status transitions.
- Lost dispatch jobs after application restarts.
- Incorrect or stale delivery tracking information.
- AI-generated support responses containing fabricated information.

Acciora addresses these problems through explicit business invariants, database transactions, asynchronous processing, secure integrations, and automated verification.

### Target Workload

| Parameter | Target |
|---|---:|
| Daily city-level orders | 50,000 |
| Mandatory simulator orders | 200 |
| Mandatory simulator riders | 100 |
| Evaluation workload orders | 300 |
| Evaluation workload riders | 100 |
| Evaluation submission window | 120 seconds |
| Rider location update interval | 5 seconds |
| Rider offline threshold | 60 seconds |
| Delivery offer lifetime | 30 seconds |
| Required double assignments | 0 |
| Required capacity violations | 0 |

These are design and evaluation targets, not measured production results.

Actual benchmark results are reported separately after execution.

---

## Engineering Objectives

Acciora is designed around the following objectives:

1. Maintain correctness under concurrent requests.
2. Prevent duplicate business effects.
3. Keep dispatch processing outside HTTP request execution.
4. Preserve recoverable work during infrastructure interruptions.
5. Provide timely and accurate tracking updates.
6. Enforce authorization at resource boundaries.
7. Integrate AI without compromising application integrity.
8. Demonstrate reproducible development and deployment.
9. Verify critical behavior using real PostgreSQL and Redis.
10. Maintain a modular and understandable codebase.

The system intentionally prioritizes correctness before optimization.

Additional infrastructure is introduced only when it addresses a defined requirement.

---

## Core Features

### Customer

- Account registration and authentication.
- Restaurant discovery.
- Idempotent order creation.
- Order history.
- Payment status visibility.
- Order cancellation where permitted.
- Live delivery tracking.
- Rider location visualization.
- Estimated delivery time.
- AI-powered order support.

### Restaurant

- Secure role-based authentication.
- Incoming order management.
- Payment-aware order acceptance.
- Food preparation status updates.
- Ready-for-pickup confirmation.
- Active and historical order visibility.
- Delivery progress monitoring.

### Rider

- Availability management.
- Periodic location updates.
- Automatic online and offline detection.
- Nearby delivery offers.
- Offer expiration countdown.
- Atomic offer acceptance.
- Capacity-aware assignment management.
- Pickup confirmation.
- Delivery completion.

### Administrator

- Operational dashboard.
- Order lifecycle monitoring.
- Rider availability monitoring.
- Capacity utilization.
- Dispatch backlog visibility.
- Delayed-order classification.
- AI-assisted operational analysis.

### Cross-Cutting Capabilities

- JWT authentication.
- Resource ownership enforcement.
- Structured API errors.
- Durable idempotency.
- Signed payment webhooks.
- Asynchronous dispatch.
- Real-time event streaming.
- Transactional consistency.
- Automated integration testing.
- Light and dark frontend themes.

---

## Technology Stack

### Backend

| Technology | Responsibility |
|---|---|
| Java 25 | Primary backend language |
| Spring Boot | Application framework |
| Spring MVC | REST APIs and SSE |
| Spring Security | Authentication and authorization |
| Spring Data JPA | Persistence abstraction |
| Hibernate | Object-relational mapping |
| Bean Validation | Request validation |
| Spring Data Redis | Redis integration |
| Spring AI | Language model and tool integration |
| SpringDoc OpenAPI | Interactive API documentation |
| Maven Wrapper | Reproducible builds |

### Data and Infrastructure

| Technology | Responsibility |
|---|---|
| PostgreSQL | Authoritative business data |
| Redis GEO | Geographic rider discovery |
| Redis Streams | Asynchronous work distribution |
| Redis Pub/Sub | Live event distribution |
| Flyway | Versioned database migrations |
| Docker | Containerized environments |
| Docker Compose | Local infrastructure orchestration |

### Frontend

| Technology | Responsibility |
|---|---|
| React | User interface |
| TypeScript | Type safety |
| Vite | Frontend build tooling |
| Tailwind CSS | Styling and responsive layouts |
| React Router | Application navigation |
| TanStack Query | Server-state management |
| React Context | Authentication and theme |
| Leaflet | Geographic visualization |
| React Leaflet | React map integration |
| Lucide React | Interface icons |

### Testing and Quality

| Technology | Responsibility |
|---|---|
| JUnit | Backend automated tests |
| Mockito | Isolated dependency testing |
| Testcontainers | Real infrastructure integration |
| JaCoCo | Backend coverage measurement |
| Vitest | Frontend automated testing |
| React Testing Library | Component behavior verification |
| Playwright | Browser end-to-end testing |
| k6 | Load and performance testing |
| ESLint | Frontend static analysis |
| Prettier | Frontend formatting |

Exact dependency versions are maintained in the build manifests and lockfiles.

---

## System Architecture

Acciora uses a modular monolith architecture with independently organized business modules and shared infrastructure.

This approach provides clear domain boundaries without introducing the deployment and coordination complexity of distributed microservices.

```mermaid
flowchart TB
    subgraph Clients
        C[Customer]
        R[Restaurant]
        D[Rider]
        A[Administrator]
    end

    subgraph Frontend
        UI[React and TypeScript]
        TRACK[Live Tracking Interface]
        CHAT[AI Support Interface]
    end

    subgraph Backend
        API[REST API and Security]
        AUTH[Authentication]
        ORDER[Order Management]
        PAY[Payment Processing]
        RIDER[Rider Management]
        DISPATCH[Dispatch Workers]
        SSE[SSE Tracking]
        AI[AI Support]
        OPS[Operations]
        OUTBOX[Outbox Publisher]
    end

    subgraph Infrastructure
        PG[(PostgreSQL)]
        GEO[(Redis GEO)]
        STREAM[(Redis Streams)]
        PUB[(Redis Pub/Sub)]
    end

    LLM[External AI Provider]

    C --> UI
    R --> UI
    D --> UI
    A --> UI
    UI --> API
    UI --> TRACK
    UI --> CHAT
    TRACK --> SSE
    CHAT --> API
    API --> AUTH
    API --> ORDER
    API --> PAY
    API --> RIDER
    API --> AI
    API --> OPS
    AUTH --> PG
    ORDER --> PG
    PAY --> PG
    RIDER --> PG
    RIDER --> GEO
    PG --> OUTBOX
    OUTBOX --> STREAM
    STREAM --> DISPATCH
    DISPATCH --> GEO
    DISPATCH --> PG
    OUTBOX --> PUB
    RIDER --> PUB
    PUB --> SSE
    SSE --> PG
    SSE --> GEO
    AI --> LLM
    AI --> PG
    AI --> GEO
    OPS --> PG
    OPS --> GEO
```

### Architectural Principles

- PostgreSQL owns durable business state.
- Redis provides fast, recoverable operational infrastructure.
- HTTP requests perform bounded synchronous operations.
- Background workers execute dispatch processing.
- Business invariants are enforced transactionally.
- Real-time events are published only from valid state changes.
- AI tools operate through authorized application services.
- Modules communicate through explicit interfaces and events.
- Controllers do not directly manage persistence transactions.

### Backend Request Flow

```mermaid
flowchart LR
    A[HTTP Request] --> B[Security Filter]
    B --> C[Controller]
    C --> D[Validation]
    D --> E[Application Service]
    E --> F[Domain Rules]
    F --> G[Repository]
    G --> H[(PostgreSQL)]
    E --> I[Response Mapping]
    I --> J[HTTP Response]
```

---

## Application Modules

| Module | Responsibility |
|---|---|
| Auth | Registration, login, JWT and identity |
| Actors | Customer, restaurant and rider profiles |
| Orders | Order creation and lifecycle |
| Payments | Webhook verification and payment persistence |
| Riders | Location, availability and capacity |
| Dispatch | Candidate selection, offers and assignments |
| Tracking | SSE, snapshots and location events |
| ETA | Delivery duration estimation |
| Support | AI tools and customer assistance |
| Operations | Administrative metrics and delay analysis |
| Evaluation | Controlled actor generation |
| Shared | Errors, configuration and infrastructure |

Modules remain part of a single deployable backend.

Business logic belongs to the appropriate module rather than accumulating inside shared utilities.

---

## Order Lifecycle

Every order follows an explicit state machine.

```mermaid
stateDiagram-v2
    [*] --> PLACED
    PLACED --> ACCEPTED: Paid and accepted
    ACCEPTED --> READY: Preparation complete
    READY --> PICKED_UP: Assigned rider pickup
    PICKED_UP --> DELIVERED: Delivery complete
    PLACED --> CANCELLED: Authorized cancellation
    ACCEPTED --> CANCELLED: Restaurant cancellation
    DELIVERED --> [*]
    CANCELLED --> [*]
```

### State Responsibilities

| State | Meaning |
|---|---|
| PLACED | Order created successfully |
| ACCEPTED | Restaurant accepted a paid order |
| READY | Food preparation completed |
| PICKED_UP | Assigned rider collected the order |
| DELIVERED | Delivery completed |
| CANCELLED | Order terminated through a permitted cancellation |

Payment status is maintained independently from fulfillment status.

An order may be placed before payment confirmation, but it cannot be accepted by the restaurant until payment succeeds.

Terminal orders cannot return to active states.

### Idempotent Order Creation

Order creation requires an Idempotency-Key header.

The server stores the request identity and its associated result durably.

```mermaid
flowchart TD
    A[Create Order Request] --> B[Validate Identity and Payload]
    B --> C{Idempotency Key Exists?}
    C -->|No| D[Create Order Transactionally]
    D --> E[Persist Request Result]
    E --> F[Return Created Order]
    C -->|Yes| G{Equivalent Payload?}
    G -->|Yes| H[Return Original Result]
    G -->|No| I[Return Conflict]
```

This protects against duplicate orders caused by network failures, retries, or concurrent submissions.

---

## Asynchronous Dispatch

Rider selection is performed by background workers.

Order creation and status-update requests do not synchronously execute rider discovery or wait for a rider to accept an offer.

### Dispatch Workflow

```mermaid
sequenceDiagram
    participant R as Restaurant
    participant API as Order API
    participant DB as PostgreSQL
    participant O as Outbox Publisher
    participant Q as Redis Streams
    participant W as Dispatch Worker
    participant G as Redis GEO
    participant D as Rider

    R->>API: Accept paid order
    API->>DB: Update order and persist dispatch event
    DB-->>API: Transaction committed
    API-->>R: Successful response
    O->>DB: Read pending outbox event
    O->>Q: Publish dispatch message
    Q->>W: Deliver message
    W->>G: Discover nearby riders
    G-->>W: Geographic candidates
    W->>DB: Validate eligibility and create offer
    D->>API: Retrieve pending offers
    API-->>D: Actionable offer
    D->>API: Accept offer
    API->>DB: Atomic assignment transaction
    DB-->>API: Assignment committed
    API-->>D: Assignment confirmation
```

### Candidate Eligibility

A rider is eligible when:

- The rider account is active.
- The rider has enabled availability.
- Location information is sufficiently fresh.
- The rider is within the configured search radius.
- Remaining capacity is greater than zero.
- The rider satisfies applicable dispatch rules.

Eligible riders are ranked primarily by distance from the restaurant.

Stable tie-breaking prevents inconsistent candidate ordering.

### Offer Expiration

Each delivery offer has a limited acceptance window.

An expired offer cannot create an assignment.

When an offer expires, the dispatch worker evaluates another eligible rider.

If no eligible rider exists, the order remains recoverable and may be retried according to the configured dispatch policy.

Orders are not silently discarded because riders are temporarily unavailable.

---

## Concurrency and Data Consistency

Concurrency correctness is a central engineering objective.

Multiple workers and riders may attempt to modify related business resources simultaneously.

Acciora uses database-level mechanisms rather than relying exclusively on application-memory synchronization.

### Primary Protection Mechanisms

| Mechanism | Purpose |
|---|---|
| Database transactions | Atomic business operations |
| Pessimistic row locking | Serialize conflicting modifications |
| Unique constraints | Prevent duplicate active assignments |
| Check constraints | Protect valid capacity values |
| Durable idempotency | Prevent repeated business effects |
| Consistent lock ordering | Reduce deadlock risk |
| Transactional outbox | Preserve asynchronous work |
| Worker leases | Recover interrupted processing |

### Atomic Offer Acceptance

```mermaid
flowchart TD
    A[Offer Acceptance Request] --> B[Authenticate Rider]
    B --> C[Begin Transaction]
    C --> D[Acquire Required Database Locks]
    D --> E{Order Still Assignable?}
    E -->|No| X[Reject and Roll Back]
    E -->|Yes| F{Offer Still Valid?}
    F -->|No| X
    F -->|Yes| G{Rider Has Capacity?}
    G -->|No| X
    G -->|Yes| H[Create Assignment]
    H --> I[Update Rider Capacity]
    I --> J[Mark Offer Accepted]
    J --> K[Persist Outbox Event]
    K --> L[Commit Transaction]
    L --> M[Return Assignment]
```

All related changes succeed together or fail together.

The system must preserve these invariants:

- An order cannot have multiple active assignments.
- A rider cannot exceed assigned capacity.
- An expired offer cannot create an assignment.
- A terminal order cannot receive a new assignment.
- Assignment termination cannot release capacity twice.

### Capacity Example

Assume a rider has a capacity of two active deliveries.

| Operation | Active assignments | Remaining capacity |
|---|---:|---:|
| Initial state | 0 | 2 |
| Accept order A | 1 | 1 |
| Accept order B | 2 | 0 |
| Attempt order C | 2 | 0 |
| Deliver order A | 1 | 1 |
| Accept order C | 2 | 0 |

The third assignment is rejected while the rider is at maximum capacity.

Capacity becomes available only after a valid assignment termination.

---

## Rider Location Management

Riders periodically submit geographic coordinates through an authenticated API.

Redis GEO supports efficient nearby-rider discovery.

Location metadata maintains freshness and ordering information.

```mermaid
flowchart LR
    A[Rider Device] -->|Every 5 seconds| B[Location API]
    B --> C[Validate Identity and Coordinates]
    C --> D[Atomic Redis Update]
    D --> E[(Geographic Index)]
    D --> F[(Location Metadata)]
    D --> G[Location Event]
    G --> H[Tracking Subscribers]
    E --> I[Dispatch Candidate Search]
    F --> I
```

### Online and Offline Detection

A rider becomes offline when the latest accepted location update reaches the configured freshness threshold.

Online status is distinct from availability.

A rider may be online but unavailable for new assignments.

Offline detection prevents new assignments without silently cancelling existing deliveries.

Stale tracking information is explicitly identified.

---

## Real-Time Tracking

Acciora uses Server-Sent Events to deliver live order updates.

SSE is appropriate because tracking primarily requires server-to-client communication.

Clients continue using ordinary REST APIs for commands and location submissions.

### Tracking Flow

```mermaid
sequenceDiagram
    participant C as Customer
    participant API as Tracking API
    participant DB as PostgreSQL
    participant R as Redis
    participant S as SSE Stream

    C->>API: Subscribe to order tracking
    API->>API: Validate JWT and ownership
    API->>DB: Read authoritative order state
    API->>R: Read latest rider location
    API-->>C: Initial tracking snapshot
    R->>S: Location or status event
    S-->>C: Live tracking update
    R->>S: Subsequent event
    S-->>C: Updated state
    Note over C,S: Heartbeats maintain connection awareness
    C->>API: Reconnect after interruption
    API-->>C: Current authoritative snapshot
```

### Tracking Information

The tracking interface can display:

- Current order status.
- Payment status.
- Assigned rider.
- Restaurant location.
- Delivery location.
- Latest rider coordinates.
- Rider location freshness.
- Estimated delivery duration.
- Connection status.

The client must not represent disconnected or stale information as live.

---

## ETA Calculation

Delivery estimates use the current order stage and available geographic information.

The initial implementation uses Haversine distance with configurable road-distance and travel-speed approximations.

Before pickup:

    ETA = travel time to restaurant
        + remaining preparation or waiting time
        + travel time to customer

After pickup:

    ETA = travel time from rider to customer

The system distinguishes estimated arrival time from guaranteed arrival time.

ETA may be unavailable when:

- No rider has been assigned.
- Rider location is stale.
- Required coordinates are missing.
- Insufficient information exists.

Acciora does not claim access to live traffic or road-routing information unless such an integration is explicitly implemented.

---

## Payment Processing

Payment confirmation is handled through a signed webhook.

The application does not trust payment status submitted directly by customers.

### Webhook Processing

```mermaid
flowchart TD
    A[Payment Webhook] --> B[Read Original Request Bytes]
    B --> C[Verify HMAC Signature]
    C --> D{Valid Signature?}
    D -->|No| X[Reject Request]
    D -->|Yes| E[Validate Timestamp and Payload]
    E --> F{Event Already Processed?}
    F -->|Yes| G[Return Idempotent Result]
    F -->|No| H[Validate Order and Amount]
    H --> I[Persist Payment Event]
    I --> J[Update Payment State]
    J --> K[Commit Transaction]
    K --> L[Return Success]
```

### Security Properties

- HMAC-SHA256 signature verification.
- Original request-body verification.
- Timestamp validation.
- Constant-time signature comparison.
- Durable external event identifiers.
- Exact monetary amount validation.
- Duplicate payment protection.
- Environment-managed signing secrets.

Payment confirmation does not automatically accept an order.

Restaurant acceptance remains a separate authorized business operation.

---

## AI-Powered Support

Acciora integrates a language model through Spring AI.

The model can retrieve application information using controlled, read-only tools.

It does not directly query unrestricted databases or modify business state.

```mermaid
flowchart TD
    A[Customer or Administrator] --> B[Support API]
    B --> C[Authentication and Authorization]
    C --> D[Spring AI Orchestrator]
    D --> E[Language Model]
    E --> F{Tool Required?}
    F -->|Yes| G[Authorized Tool Execution]
    G --> H[Application Services]
    H --> I[(PostgreSQL)]
    H --> J[(Redis)]
    H --> K[Deterministic Delay Classification]
    G --> E
    F -->|No| L[Response Construction]
    E --> L
    L --> M[Grounded Support Response]
    D -->|Provider Failure| N[Explicit Deterministic Fallback]
```

### Supported Questions

- Where is my order?
- Has my payment been confirmed?
- Has a rider been assigned?
- Why is my delivery delayed?
- What is my estimated delivery time?
- Which orders are experiencing dispatch delays?

### Delay Classification

The application evaluates operational evidence before presenting a delay explanation.

| Category | Meaning |
|---|---|
| PAYMENT_PENDING | Payment confirmation is outstanding |
| RESTAURANT_ACCEPTANCE_DELAY | Restaurant acceptance is overdue |
| PREPARATION_DELAY | Preparation exceeds the expected threshold |
| RIDER_UNAVAILABLE | No eligible rider is currently available |
| ASSIGNMENT_DELAY | Rider assignment is taking longer than expected |
| PICKUP_DELAY | Pickup is overdue |
| RIDER_OFFLINE | Assigned rider location is stale |
| DELIVERY_DELAY | Delivery exceeds the applicable expectation |
| NO_DELAY | No supported delay condition is detected |
| INSUFFICIENT_DATA | Available evidence is inadequate |

The AI explains these findings using actual application data.

If the provider is unavailable, the application may return a deterministic response clearly identified as a fallback.

A fallback is not represented as successful AI tool calling.

---

## Database Design

PostgreSQL stores authoritative application state.

The following diagram presents the conceptual relationships. The implemented Flyway migrations define the exact physical schema.

```mermaid
erDiagram
    USERS ||--o| CUSTOMERS : identifies
    USERS ||--o| RESTAURANTS : identifies
    USERS ||--o| RIDERS : identifies
    CUSTOMERS ||--o{ ORDERS : places
    RESTAURANTS ||--o{ ORDERS : receives
    ORDERS ||--o{ ORDER_STATUS_HISTORY : records
    ORDERS ||--o{ PAYMENT_EVENTS : receives
    ORDERS ||--o{ DISPATCH_JOBS : schedules
    ORDERS ||--o{ DELIVERY_OFFERS : generates
    RIDERS ||--o{ DELIVERY_OFFERS : receives
    ORDERS ||--o{ ASSIGNMENTS : maintains
    RIDERS ||--o{ ASSIGNMENTS : handles
    USERS ||--o{ IDEMPOTENCY_RECORDS : owns
```

### Data Responsibilities

| Data | Storage |
|---|---|
| User identities and roles | PostgreSQL |
| Orders and lifecycle history | PostgreSQL |
| Payment events | PostgreSQL |
| Delivery offers | PostgreSQL |
| Assignments and capacity | PostgreSQL |
| Idempotency records | PostgreSQL |
| Dispatch jobs | PostgreSQL |
| Transactional outbox | PostgreSQL |
| Latest rider locations | Redis |
| Geographic indexes | Redis |
| Work distribution | Redis Streams |
| Live event distribution | Redis Pub/Sub |

Redis is not the authoritative source for assignment ownership or rider capacity.

Database migrations are managed through Flyway.

---

## API Reference

Interactive API documentation is available at:

    /docs

### Mandatory Endpoints

| Method | Endpoint | Responsibility |
|---|---|---|
| POST | /api/orders | Create an idempotent order |
| POST | /api/orders/{id}/status | Update order lifecycle |
| GET | /api/orders/{id} | Retrieve order information |
| GET | /api/orders/{id}/track | Subscribe to live tracking |
| POST | /api/riders/{id}/location | Submit rider location |
| GET | /api/riders/{id}/offers | Retrieve actionable offers |
| POST | /api/riders/{id}/offers/{offerId}/accept | Accept delivery offer |
| POST | /api/payments/webhook | Confirm signed payment |
| POST | /api/support/ask | Request AI support |
| POST | /api/eval/actors | Generate evaluation actors |

Additional authentication, discovery, listing, availability, and administration endpoints are documented through OpenAPI.

### Authentication

Protected requests use:

    Authorization: Bearer <access-token>

### Order Creation

    POST /api/orders
    Authorization: Bearer <customer-token>
    Idempotency-Key: <unique-request-key>
    Content-Type: application/json

The response includes at minimum:

```json
{
  "id": "<order-id>",
  "status": "PLACED",
  "total": 499.00
}
```

### Evaluation Actor Generation

The evaluation endpoint is disabled by default.

Set `EVAL_ENABLED=true` only in an isolated evaluation environment, then call
`POST /api/eval/actors` without ordinary JWT authentication. Disabled mode returns
404. Each request creates an independent persisted actor set, with at most 1,000
actors in total.

When explicitly enabled, it accepts:

```json
{
  "riders": 100,
  "restaurants": 5,
  "customers": 100,
  "near": {
    "lat": 21.1458,
    "lng": 79.0882
  },
  "rider_capacity": 2
}
```

Response structure:

```json
{
  "riders": [
    {
      "id": "<rider-id>",
      "token": "<rider-token>",
      "capacity": 2
    }
  ],
  "restaurants": [
    {
      "id": "<restaurant-id>",
      "token": "<restaurant-token>"
    }
  ],
  "customers": [
    {
      "id": "<customer-id>",
      "token": "<customer-token>"
    }
  ]
}
```

Generated actors use ordinary application authentication and authorization.

Riders start available, with the requested capacity and a fresh location at
`near`; restaurants are created at the same coordinates. Riders must keep sending
ordinary location updates (normally every five seconds); initial provisioning
does not bypass the normal offline threshold. Full-range latitude metadata is
preserved, but Redis GEO discovery only supports ±85.05112878°.

Tokens use `JWT_EXPIRATION_SECONDS` (default 1,800 seconds). Keep this longer than
the entire workload, including setup. Generated accounts have no reusable login
password; use the returned tokens. Failed provisioning rolls back PostgreSQL and
attempts to remove only that request's initial Redis locations.

### Rider Offers

```json
{
  "offers": [
    {
      "offer_id": "<offer-id>",
      "order_id": "<order-id>"
    }
  ]
}
```

### Payment Webhook

```json
{
  "id": "<external-event-id>",
  "type": "payment.succeeded",
  "data": {
    "order_id": "<order-id>",
    "amount": 499.00
  }
}
```

Signature header:

    X-Signature: t=<unix-seconds>,v1=<hex-hmac-sha256>

The signature is calculated over:

    <timestamp>.<original-raw-request-body>

Use the configured webhook signing secret.

Never expose the signing secret in frontend code.

### API Errors

The API distinguishes:

| Status | Meaning |
|---|---|
| 400 | Invalid request |
| 401 | Missing or invalid authentication |
| 403 | Insufficient permission |
| 404 | Resource not found |
| 409 | Business or concurrency conflict |
| 429 | Request limit exceeded, when enabled |
| 500 | Unexpected internal failure |
| 503 | Temporarily unavailable dependency |

Refer to API_CONTRACT.md for complete request schemas and error contracts.

---

## Repository Structure

```text
Acciora/
├── backend/
│   ├── .mvn/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/
│   │   │   └── resources/
│   │   │       └── db/migration/
│   │   └── test/
│   ├── mvnw
│   ├── mvnw.cmd
│   ├── pom.xml
│   └── Dockerfile
├── frontend/
│   ├── src/
│   │   ├── app/
│   │   ├── features/
│   │   ├── shared/
│   │   └── styles/
│   ├── tests/
│   ├── package.json
│   └── package-lock.json
├── simulator/
├── docs/
│   ├── REQUIREMENTS.md
│   ├── ARCHITECTURE.md
│   ├── API_CONTRACT.md
│   ├── ENGINEERING.md
│   ├── TESTING.md
│   ├── FRONTEND.md
│   └── PLAN.md
├── .github/
│   └── workflows/
├── .env.example
├── .gitignore
├── compose.yaml
├── AGENTS.md
└── README.md
```

This represents the intended repository organization.

The final README must reflect the actual implemented directory structure.

---

## Getting Started

### Prerequisites

Install or verify:

- Java Development Kit 25.
- Node.js 24 LTS.
- npm.
- Git.
- Docker Engine or Docker Desktop.
- Docker Compose.
- An API key for the configured AI provider.

A separate global Maven installation is not required.

The repository uses Maven Wrapper.

### Verify the Environment

```bash
java -version
javac -version
node --version
npm --version
git --version
docker version
docker compose version
docker run --rm hello-world
```

Ensure Docker can execute containers before attempting integration tests.

### Clone the Repository

```bash
git clone https://github.com/<owner>/Acciora.git
cd Acciora
```

Replace the repository owner with the actual published repository location.

---

## Environment Configuration

Copy the supplied environment example.

Linux or macOS:

```bash
cp .env.example .env
```

Windows CMD:

```cmd
copy .env.example .env
```

Windows PowerShell:

```powershell
Copy-Item .env.example .env
```

### Configuration Categories

| Configuration | Purpose |
|---|---|
| Database connection | PostgreSQL connectivity |
| Redis connection | Geographic and messaging infrastructure |
| JWT signing secret | Token security |
| Webhook signing secret | Payment verification |
| AI provider credentials | Model integration |
| AI model identifier | Selected language model |
| Evaluation mode | Controlled actor generation |
| Allowed frontend origins | CORS configuration |
| Dispatch settings | Search radius and retry behavior |
| Rider freshness settings | Online and offline detection |
| Tracking settings | SSE resource management |

The actual variable names and development defaults are maintained in .env.example and application configuration files.

Do not commit the populated .env file.

Do not use evaluation credentials in unrelated production environments.

---

## Running the Application

### Step 1 — Start Infrastructure

From the repository root:

```bash
docker compose up -d
docker compose ps
```

Verify PostgreSQL and Redis are healthy.

### Step 2 — Start the Backend

Linux or macOS:

```bash
cd backend
./mvnw spring-boot:run
```

Windows:

```cmd
cd backend
mvnw.cmd spring-boot:run
```

Ensure required environment variables are available to the backend process.

The application applies configured Flyway migrations during startup.

### Step 3 — Start the Frontend

Open another terminal:

```bash
cd frontend
npm ci
npm run dev
```

### Default Local Addresses

| Service | Address |
|---|---|
| Frontend | http://localhost:5173 |
| Backend | http://localhost:8080 |
| API documentation | http://localhost:8080/docs |
| Health endpoint | http://localhost:8080/actuator/health |

These addresses assume the documented development configuration.

### Stop Infrastructure

```bash
docker compose down
```

Do not remove persistent volumes unless intentionally resetting disposable development data.

---

## Testing Strategy

Acciora follows Test-Driven Development.

Each requirement is implemented through repeated RED, GREEN, and REFACTOR cycles before final verification.

```mermaid
flowchart LR
    A[Requirement] --> B[RED: Failing Test]
    B --> C[GREEN: Implementation]
    C --> D[REFACTOR]
    D --> E[Regression Verification]
    E --> F{Requirement Complete?}
    F -->|No| B
    F -->|Yes| G[Commit and Push]
```

### Testing Layers

| Layer | Responsibility |
|---|---|
| Unit | Domain rules and isolated behavior |
| Integration | Real PostgreSQL and Redis interactions |
| API contract | Request and response compatibility |
| Concurrency | Competing transactions and race conditions |
| Recovery | Worker interruption and duplicate processing |
| Component | Frontend behavior |
| End-to-end | Integrated user workflows |
| Load | Throughput, latency and integrity |

### Critical Test Scenarios

- Concurrent duplicate order creation.
- Invalid order transitions.
- Unauthorized resource access.
- Duplicate payment webhooks.
- Incorrect payment signatures.
- Offline rider exclusion.
- Offer expiration.
- Concurrent acceptance of the same order.
- Rider capacity contention.
- Cancellation and acceptance races.
- Duplicate worker messages.
- Worker restart recovery.
- Repeated capacity release.
- SSE reconnection and event ordering.
- AI tool authorization.
- AI provider failure handling.

### Run Backend Verification

Linux or macOS:

```bash
cd backend
./mvnw clean verify
```

Windows:

```cmd
cd backend
mvnw.cmd clean verify
```

Docker must be available for Testcontainers integration tests.

### Run Frontend Verification

```bash
cd frontend
npm ci
npm run lint
npm run test
npm run build
```

### Run Browser Tests

```bash
cd frontend
npx playwright install
npx playwright test
```

### Coverage Targets

| Metric | Target |
|---|---:|
| Backend line coverage | 90% |
| Backend branch coverage | 85% |
| Frontend coverage | 75% |

Coverage targets do not replace meaningful behavioral assertions.

Concurrency guarantees require real database integration tests.

---

## Simulator and Load Testing

The simulator exercises the application through actual HTTP APIs.

It must not bypass authentication or directly manipulate business state to manufacture successful results.

### Mandatory Simulation

| Parameter | Value |
|---|---:|
| Orders | 200 |
| Riders | 100 |
| Location interval | 5 seconds |
| Default rider capacity | 2 |

### Evaluation Simulation

| Parameter | Value |
|---|---:|
| Orders | 300 |
| Riders | 100 |
| Submission window | 120 seconds |
| Average order submission rate | 2.5 orders/second |
| Rider location update rate | 20 updates/second |
| Maximum simultaneous capacity | 200 assignments |

The simulator exercises:

- Actor generation.
- Authentication.
- Order creation.
- Payment confirmation.
- Restaurant acceptance.
- Rider location updates.
- Offer retrieval.
- Offer acceptance.
- Pickup and delivery.
- Capacity release.
- Offer expiration and retry.

### Simulator Reporting

Reports should include:

- Orders submitted.
- Orders successfully created.
- Orders assigned.
- Orders delivered.
- Orders awaiting assignment.
- Offers created and expired.
- Failed requests.
- Response latency percentiles.
- Double assignments.
- Capacity violations.
- Final database integrity results.

Exact simulator execution commands must be added after implementation.

Implemented commands (run from `simulator/`, Node.js 24, no dependencies):

```bash
npm test                        # simulator unit tests (no external packages required)
PAYMENT_WEBHOOK_SECRET=... npm run smoke
PAYMENT_WEBHOOK_SECRET=... npm run mandatory
PAYMENT_WEBHOOK_SECRET=... npm run evaluation
PAYMENT_WEBHOOK_SECRET=... npm run contention
```

The backend must be running with `EVAL_ENABLED=true` for actor provisioning.
Override the target and workload with flags such as
`--base-url`, `--orders`, `--riders`, `--arrival-rate`, `--seed`,
`--ignore-offer-ratio`, `--offline-rider-ratio` and `--report`.
Remote (non-localhost) targets additionally require `--allow-remote`.
Reports are written as JSON under `simulator/reports/`; access tokens are never
included in a report.

The simulator must report incomplete work honestly.

With 100 riders and capacity two, only 200 simultaneous assignments are possible until capacity is released.

---

## Security

Acciora uses layered security controls.

### Authentication and Authorization

- JWT-based authentication.
- Secure password hashing.
- Role-based endpoint restrictions.
- Resource-level ownership checks.
- Token expiration enforcement.
- Restricted privileged actor creation.

### Application Security

- Request validation.
- Structured error handling.
- Parameterized persistence operations.
- Controlled CORS.
- Environment-managed secrets.
- Bounded request processing.
- Sensitive-data redaction.

### Payment Security

- Signed webhook verification.
- Timestamp validation.
- Durable replay protection.
- Exact amount validation.

### AI Security

- Read-only tools.
- Authenticated identity propagation.
- Resource ownership checks.
- Bounded tool execution.
- No unrestricted SQL execution.
- No AI-controlled order or payment mutations.

### Evaluation Security

Evaluation actor generation is disabled unless explicitly enabled.

The evaluation environment must not expose unrelated production data.

---

## Reliability and Recovery

Acciora assumes that infrastructure and application processes may fail.

### Transactional Outbox

Business state and corresponding durable events are persisted in the same database transaction.

This prevents committed business operations from silently losing required asynchronous work.

### Worker Recovery

Dispatch workers use durable job state, recoverable processing leases, and duplicate-safe execution.

Redis Streams support asynchronous work delivery.

PostgreSQL preserves the authoritative information needed to reconcile interrupted work.

### Failure Handling

| Failure | Expected behavior |
|---|---|
| Duplicate order request | Return original result |
| Duplicate webhook | Prevent repeated payment effects |
| Worker interruption | Recover unfinished work |
| Expired processing lease | Allow safe reassignment of work |
| Redis interruption | Preserve durable business state |
| No eligible rider | Retain order for retry |
| SSE disconnection | Reconnect and restore current snapshot |
| AI provider timeout | Return explicit controlled fallback |
| Database transaction failure | Roll back related business changes |

---

## Observability

The application should expose sufficient operational information to diagnose failures and understand dispatch behavior.

### Structured Logging

Relevant logs include:

- Request correlation identifiers.
- Order identifiers.
- Dispatch job identifiers.
- Offer identifiers.
- Assignment outcomes.
- Worker retry attempts.
- Payment verification outcomes.
- AI provider failures.

Do not log passwords, access tokens, webhook secrets, or unnecessary sensitive location data.

### Operational Metrics

- HTTP request latency.
- HTTP error rate.
- Dispatch backlog.
- Dispatch processing duration.
- Active and expired offers.
- Online riders.
- Available rider capacity.
- Active assignments.
- Worker retries.
- SSE connections.
- AI response latency.
- AI provider failure rate.

Expose only the operational endpoints appropriate for the configured environment.

---

## CI/CD

GitHub Actions provides automated quality verification.

```mermaid
flowchart LR
    A[Verified Requirement] --> B[Git Push]
    B --> C[GitHub Actions]
    C --> D[Backend Verification]
    C --> E[Frontend Verification]
    D --> F[Quality Gate]
    E --> F
    F -->|Pass| G[Deployment Eligible]
    F -->|Fail| H[Resolve Failure]
```

### Backend Pipeline

- Configure Java.
- Resolve Maven dependencies.
- Compile application.
- Execute automated tests.
- Execute infrastructure integration tests.
- Verify coverage.
- Build application artifact.

### Frontend Pipeline

- Configure Node.js.
- Install locked dependencies.
- Run static analysis.
- Run automated tests.
- Verify TypeScript.
- Build production assets.

Deployment must not be represented as successful when required verification has failed.

---

## Deployment

### Proposed Hosting Architecture

```mermaid
flowchart LR
    U[Users and Evaluators] --> F[Vercel Frontend]
    F --> B[Render Backend]
    B --> P[(Managed PostgreSQL)]
    B --> R[(Managed Redis)]
    B --> A[AI Provider]
    E[Evaluation Simulator] --> B
    G[GitHub Actions] --> F
    G --> B
```

| Component | Proposed provider |
|---|---|
| Frontend | Vercel |
| Backend | Render |
| PostgreSQL | Neon |
| Redis | Compatible managed Redis provider |
| AI | Configured Spring AI provider |
| Source control | GitHub |
| CI/CD | GitHub Actions |

Provider selection remains subject to runtime compatibility and resource limits.

### Deployment Information

| Resource | URL |
|---|---|
| Live frontend | https://acciora.vercel.app |
| Backend API (production) | https://acciora-backend.onrender.com |
| OpenAPI documentation | https://acciora-backend.onrender.com/docs |
| Health endpoint | https://acciora-backend.onrender.com/actuator/health |
| Preferred backend candidate | https://acciora-api.go.altare.global (cutover prepared; production routing unchanged without owner authorization) |
| GitHub repository | https://github.com/Amit-Saw/Acciora |

The frontend uses the single build-time `VITE_API_BASE_URL` for both REST and
SSE. Altare is prepared as the primary backend with Render as the manual
standby; `DISPATCH_ENABLED=false` disables background dispatch/outbox work on
the standby. See `deployment/altare/README.md` for the reversible
cutover/rollback procedure.

Deployment is not yet submission-ready: full role workflows and deployed workload
verification remain. On free hosting, the backend spins down after 15 minutes idle
(about 200-260 seconds to start again), and the free Redis instance has no persistence,
uses `allkeys-lru` and may restart. Dispatch work that is lost with Redis is recovered
from PostgreSQL job state; see the Deployment Verification checks below.

### Owner Actions and Accepted Risks

- **Credential rotation (deferred by owner, accepted risk):** rotate the Gemini API key
  only from Google AI Studio: create a replacement key, update Render's `AI_API_KEY`,
  redeploy, verify one support request, then delete the old key. Do not change
  `PAYMENT_WEBHOOK_SECRET` unless the evaluator issues a new value; the evaluator and
  backend must change together. Rotating `JWT_SECRET` invalidates all issued tokens.
- **Durable hosting (optional):** a paid Render instance removes spin-down and
  cold-start delays, and a persistent Key Value plan removes eviction and data loss.
- **Role demo credentials (optional):** browser testing for restaurant, rider and admin
  needs owner-approved demo accounts; evaluation actors intentionally have no reusable
  password.
- **Evaluator clarification (external):** B-005 remains open until the evaluator confirms
  any payload details beyond `docs/API_CONTRACT.md`.

### Isolated InstaBox Candidate (Blocked on Card Gate)

`deployment/instabox/` prepares the same isolated candidate on an InstaBox Free
machine (fixed 4 vCPU / 8 GiB / 20 GiB persistent `/data`): backend plus a
private, authenticated local Redis (AOF `everysec`, hourly RDB, `noeviction`),
published natively as `instabox port publish acciara-backend 8080` — no Caddy,
tunnel or custom domain. See `deployment/instabox/README.md` for the full
procedure, lifecycle limits (30 min idle pause; max-run 120→480 min with use,
5–20 min first cooldown) and validation sequence.

Verified 2026-12-24 against the signed-in dashboard: Free plan, 0 of 1
machines, but machine creation is refused until a card is added ("Add a card
before you create a sandbox on the free plan … no charge", the InstaBox
free-plan card check for accounts created after 2026-12-23). No card was
submitted. The owner action is to add the card at
https://dashboard.instabox.sh/card, after which steps 1–8 of the runbook run
unchanged. Cost remains $0 on Free.

### Isolated OCI Always Free Candidate (Not Deployed)

`deployment/oci/compose.yaml` prepares an ARM64 backend, private Redis 8.2
with AOF (`everysec`) and periodic RDB snapshots, and a Caddy HTTPS proxy.
The existing Vercel/Render deployment is **not** switched by this configuration.
Image manifests for Temurin 25 JDK/JRE, Redis 8.2, Caddy 2 and PostgreSQL 17
advertise `linux/arm64/v8`; the application itself has not yet been run on A1.
OCI currently documents [2 A1 OCPUs/12 GB and 200 GB combined boot/block
storage in the tenancy home region](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm).
Home-region stock, account eligibility and actual free billing must be checked
before provisioning. Idle Always Free VMs may be reclaimed.

Measured requirement (isolated CPU matrix, see `docs/PLAN.md` ACC-045): the
mandatory 200-order workload needs **1 CPU for functional acceptance** (all
orders delivered, zero integrity violations, strict deadlines met) and
**2 CPU to meet the NFR p95 latency objectives** (rider location 206 ms at
2 CPU versus a 200 ms objective). Peak backend memory was 578 MiB, so the
Compose file caps the backend at 2 GiB. The Always Free A1 allowance covers
this, but A1 cores differ from the test host: repeat the matrix on the
isolated VM before cutover.

1. Obtain approval and verify an **Always Free-eligible** A1 VM, boot volume,
   VCN and public IP in the account's home region; do not upgrade billing.
   Point a controlled DNS name at the VM. In OCI's security list and the VM
   firewall, allow inbound TCP 80/443 and UDP 443; restrict SSH to the
   operator's IP. Do not expose 5432, 6379 or 8080. Permit outbound Neon
   TLS and HTTPS for certificates/AI where needed.
2. Create an **isolated Neon branch** and use its **direct JDBC endpoint**
   for the application because Flyway currently shares the runtime datasource.
   Do not point the candidate at production data. Review
   [Neon pooling guidance](https://neon.com/docs/connect/connection-pooling)
   before any change to pooled application traffic; migrations need direct
   connections. Keep TLS verification and secrets in deployment configuration.
3. Copy `deployment/oci/.env.example` to `deployment/oci/.env` on the VM,
   replace every placeholder with isolated credentials and restrict file
   permissions to the operator. Never commit this file. Set an approved CORS
   origin and test-only webhook secret; enable evaluation only for isolated
   acceptance. From the repository root, run:

   ```sh
   docker compose --env-file deployment/oci/.env -f deployment/oci/compose.yaml config --quiet
   docker compose --env-file deployment/oci/.env -f deployment/oci/compose.yaml up -d --build --wait
   ```

4. Confirm HTTPS certificate issuance, `/actuator/health`, migrations, Redis
   connectivity, SSE, authorization and one-order delivery. Run controlled
   capacity diagnostics before either mandatory workload. Caddy's certificate
   state and Redis AOF reside in persistent Docker volumes; backend and Redis
   have no public port. Containers restart unless stopped; health checks do
   not replace application monitoring.
5. Schedule and **test** backups: export the isolated Neon branch using a
   direct connection; take Redis `BGSAVE` snapshots and copy them to separate
   protected storage (never copy a live AOF during rewrite). Back up Caddy
   certificate state and the deployment environment securely. Monitor disk
   usage and restore into a separate isolated environment before relying on
   any backup. Redis persistence does not replace PostgreSQL as the durable
   authority.

**Rollback:** Keep Render and the current frontend API target unchanged until
the candidate passes every acceptance gate. If a later approved cutover fails,
restore the previously recorded frontend API configuration to Render; do not
delete either database or the candidate volumes. No cutover is authorized by
these preparation steps.

### Deployment Verification

Before submission, verify:

- Database migrations.
- Redis GEO and Streams compatibility.
- Background worker execution.
- SSE connection behavior.
- JWT configuration.
- Payment webhook configuration.
- Evaluation actor generation.
- Actual AI tool calling.
- Frontend-to-backend connectivity.
- Required evaluator workload.

Browser acceptance runs with Playwright against the deployed frontend:

```bash
cd frontend
npm run test:e2e
```

Free-tier sleeping behavior, connection limits, and memory restrictions must be evaluated before relying on a hosting provider.

---

## Demonstration Guide

A complete demonstration should show the following workflow.

1. Authenticate a customer, restaurant, and rider.
2. Enable rider availability.
3. Submit rider location updates.
4. Create an order as a customer.
5. Retry the same idempotency key.
6. Confirm payment using a signed webhook.
7. Accept the paid order as the restaurant.
8. Observe asynchronous dispatch.
9. Retrieve the rider's delivery offer.
10. Accept the offer.
11. Mark the order ready.
12. Open customer live tracking.
13. Confirm rider pickup.
14. Submit additional rider location updates.
15. Ask AI support about the current order.
16. Complete delivery.
17. Verify capacity release.
18. Inspect administrative operational metrics.
19. Present concurrency and simulator results.

Additional demonstrations should cover:

- Two riders competing for the same order.
- One rider competing for assignments beyond capacity.
- Acceptance of an expired offer.
- Rider offline detection.
- Duplicate payment events.
- Worker recovery.
- AI delay classification.

Use actual application state throughout the demonstration.

---

## Performance and Verification

Performance claims must be supported by executed tests.

### Proposed Warm-System Latency Targets

| Operation | Proposed p95 target |
|---|---:|
| Rider location update | 200 ms |
| Order retrieval | 300 ms |
| Offer retrieval | 300 ms |
| Order creation | 500 ms |
| Order status update | 500 ms |
| Offer acceptance | 500 ms |
| Payment webhook | 500 ms |
| SSE event propagation | 1 second |

AI provider latency is measured separately.

### Actual Verification Results

| Metric | Result |
|---|---|
| Backend tests | 248 unit tests passed |
| Frontend tests | 79 tests passed |
| Integration tests | 264 tests passed against real PostgreSQL and Redis |
| Concurrency tests | Passed within the integration suite (assignment, capacity, payment, dispatch) |
| Backend line coverage | 95.05% (JaCoCo gate passed) |
| Backend branch coverage | 87.26% (JaCoCo gate passed) |
| Frontend coverage | 91.76% statements, 85.23% branches, 92.06% lines |
| Historical local 200-order simulator | 200/200 delivered in 39.5s with zero reported integrity violations; not a current deployed-release result |
| Historical local 300-order workload | 300/300 delivered, 119.6s submission window, zero reported integrity violations; not a current deployed-release result |
| Historical Render 200-order workload | Six attempts on earlier releases failed; best was 93/200 delivered in 1929s |
| Current-release Render 200-order workload | Not verified; earlier-release results do not establish current acceptance |
| Current-release Render 300-order workload | Not verified; the preceding Render attempt timed out provisioning actors before submitting any orders |
| Isolated Altare 200-order workload | Separate candidate run failed: 154/200 delivered, 105 missed heartbeat deadlines and 9,961 HTTP 502 responses; sandbox stop cause unconfirmed |
| Double assignments | 0 in simulator runs; also prevented by a database unique index |
| Capacity violations | 0 in simulator runs; also verified by concurrency tests |
| Deployment smoke tests | Passed on Render: one-order payment-to-delivery (12.8s) and SSE snapshot/live update |
| Deployed browser acceptance | Customer role at a Pixel 5 viewport passed with Playwright: registration, login, discovery, role guard, both themes, no horizontal overflow |
| Live AI tool calling | Passed: Gemini executed `getOrderDetails` against a deployed order |

Local results used PostgreSQL and Redis and do not establish deployed acceptance.
The historical deployed attempts above are not current-release passes. Render's free
backend may spin down, and its free Redis has no persistence and may evict data.

Do not convert targets into claimed results.

---

## Engineering Decisions

| Decision | Rationale |
|---|---|
| Modular monolith | Clear boundaries without unnecessary distributed complexity |
| Spring Boot | Mature Java ecosystem and transactional infrastructure |
| PostgreSQL | Durable relational consistency and concurrency controls |
| Redis GEO | Efficient geographic candidate discovery |
| Redis Streams | Asynchronous work distribution |
| Transactional outbox | Recoverable coordination between database and messaging |
| Pessimistic locking | Explicit protection of contested business resources |
| SSE | Simpler server-to-client tracking communication |
| Spring AI | Structured integration with language models and application tools |
| Deterministic ETA | Explainable estimates without unsupported routing claims |
| Testcontainers | Verification against real infrastructure |
| Requirement-level commits | Meaningful and independently verified development checkpoints |

Detailed implementation decisions are maintained in the internal architecture and engineering documentation.

---

## Known Limitations

The initial project intentionally excludes:

- Commercial restaurant catalog management.
- Real payment gateway checkout and financial settlement.
- Automated refunds.
- Live road traffic integration.
- Guaranteed navigation-based ETA.
- Multi-city dispatch partitioning.
- Native mobile applications.
- Large-scale distributed microservice deployment.
- Production-grade disaster recovery infrastructure.
- Training a proprietary language model.

The platform is designed for the defined engineering and evaluation scope.

Passing the specified evaluation workload does not independently establish readiness for unrestricted commercial production traffic.

Additional measured limitations must be recorded after implementation and deployment.

---

## Documentation

| Document | Purpose |
|---|---|
| [AGENTS.md](AGENTS.md) | Development agent instructions |
| [Requirements](docs/REQUIREMENTS.md) | Business rules and acceptance requirements |
| [Architecture](docs/ARCHITECTURE.md) | System design, persistence and concurrency |
| [API Contract](docs/API_CONTRACT.md) | External API specifications |
| [Engineering](docs/ENGINEERING.md) | Technology, security and development standards |
| [Testing](docs/TESTING.md) | Test scenarios and quality gates |
| [Frontend](docs/FRONTEND.md) | UI architecture and user workflows |
| [Implementation Plan](docs/PLAN.md) | Task dependencies and progress |

The README provides the public overview.

Internal documents contain implementation-specific details and authoritative specifications.

---

## Development Workflow

### Requirement-Level Development

1. Select an eligible requirement from PLAN.md.
2. Review the relevant specification.
3. Write tests demonstrating expected behavior.
4. Confirm the tests fail for the intended reason.
5. Implement the required functionality.
6. Verify the tests pass.
7. Refactor without changing behavior.
8. Execute applicable regression and integration tests.
9. Update implementation progress.
10. Commit and push the verified requirement.

Do not create a separate commit for every minor change.

### Commit Examples

```text
feat(auth): implement secure JWT authentication
feat(orders): enforce durable order idempotency
feat(dispatch): implement asynchronous rider selection
feat(dispatch): enforce atomic offer acceptance
feat(tracking): implement authenticated SSE tracking
feat(payments): verify signed payment webhooks
feat(support): integrate authorized AI tools
test(dispatch): verify assignment races and capacity
fix(dispatch): recover interrupted worker processing
docs(readme): document verified deployment and results
```

Keep commits focused on coherent, verified requirements.

Never commit credentials, generated build artifacts, or unrelated local modifications.

---

## Project Status

Current status: Planning and specification.

The following checklist must be updated as requirements are verified.

- [ ] Authentication and authorization.
- [ ] Order lifecycle and idempotency.
- [ ] Rider location and availability.
- [ ] Asynchronous dispatch.
- [ ] Atomic assignment management.
- [ ] Signed payment confirmation.
- [ ] Live tracking and ETA.
- [ ] AI-powered support.
- [ ] Operational dashboard.
- [ ] Concurrency verification.
- [ ] Mandatory simulator.
- [ ] Frontend integration.
- [ ] CI/CD verification.
- [ ] Public deployment.
- [ ] Final evaluation workload.

Optional enhancements:

- [ ] Route-compatible order batching.
- [ ] Surge-aware dispatch.
- [ ] Advanced rate limiting.

The detailed task register is maintained in docs/PLAN.md.

---

## Acknowledgements

Acciora is developed as an engineering-focused food delivery orchestration project.

The project draws on established software engineering practices, transactional database design, asynchronous processing patterns, geographic indexing, test-driven development, and modern AI tool integration.

Open-source frameworks and libraries provide the foundation for implementation.

Their respective licenses and attribution requirements must be respected.

---

**Acciora — Reliable orchestration, consistent transactions, real-time visibility.**

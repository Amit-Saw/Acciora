# Acciora

Acciora is a food-delivery orchestration application built with Spring Boot and React. It brings together orders, payment confirmation, asynchronous rider dispatch, live tracking, and AI-assisted support in one system.

## Problem

Delivery platforms must coordinate customers, restaurants, riders, payments, and location updates while requests and workers run concurrently. Acciora demonstrates how to manage that workflow without assigning the same capacity twice or relying on a browser for authorization.

## Core features

- **Orders and payments:** idempotent order creation, a controlled order lifecycle, and signed, idempotent payment webhooks.
- **Dispatch:** asynchronous rider discovery and time-limited offers, backed by database transactions and capacity checks.
- **Tracking:** authenticated server-sent events (SSE), rider location updates, and estimated delivery times.
- **Role-based workflows:** customer, restaurant, rider, and administrator interfaces, with authorization enforced by the backend.
- **AI support:** Spring AI tool calling grounded in authorized application data, with deterministic delay classification and fallback responses.

## Technology

Java 25, Spring Boot, Spring Security, Spring AI, PostgreSQL, Redis, React, TypeScript, Vite, and Docker Compose. PostgreSQL holds durable business state; Redis supports location, messaging, and tracking. See [architecture](docs/ARCHITECTURE.md) for the design and concurrency model.

## Architecture

```mermaid
flowchart LR
    U[Users] --> UI[React frontend]
    UI -->|REST and authenticated SSE| API[Spring Boot API]
    API --> DB[(PostgreSQL)]
    API --> R[(Redis)]
    DB -->|transactional outbox| W[Dispatch workers]
    W --> R
    W --> DB
    API -->|authorized tool calls| AI[AI provider]
```

The backend is a modular monolith. Order and payment state is committed to PostgreSQL; an outbox and Redis Streams allow dispatch work to proceed asynchronously. Workers must handle retries and duplicate messages; delivery is not claimed to be exactly once.

## Order workflow

1. A customer creates an order using an idempotency key.
2. A signed payment event confirms payment; the restaurant accepts the order and marks it ready.
3. Dispatch discovers eligible riders and issues offers. A rider accepts an offer subject to capacity and assignment checks.
4. The rider picks up and delivers the order. The customer can follow updates through authenticated SSE.

The [API contract](docs/API_CONTRACT.md) defines the exact states, permissions, and payloads.

## API and live demo

- Frontend: <https://acciora.vercel.app>
- Primary backend: <https://acciora-api.go.altare.global>
- Swagger UI: <https://acciora-api.go.altare.global/docs>
- Repository: <https://github.com/Amit-Saw/Acciora>

The API includes authentication, orders, restaurant and rider operations, payment webhooks, tracking, evaluator actor generation, and AI support. Most endpoints require a bearer token; role and resource ownership are enforced server-side. See the [API contract](docs/API_CONTRACT.md) for details.

Render is an intended **manual standby**, not automatic failover. Its worker inactivity must be verified before relying on it. Deployment and rollback boundaries are in the [Altare guide](deployment/altare/README.md).

## Run locally

Install Java 25, Node.js 24, Docker and Docker Compose. The backend includes a Maven Wrapper.

1. Copy `.env.example` to `.env`. Set a random `JWT_SECRET` with at least 256 bits of key material. For the bundled Compose database, set `DATABASE_PASSWORD=acciora`. The webhook secret in the example is for local development only.
2. Export the `.env` variables in the shell or IDE running the backend. Spring Boot does not automatically load this file.
3. From the repository root, start PostgreSQL and Redis:

   ```sh
   docker compose up -d
   docker compose ps
   ```

4. In a terminal with those variables exported, start the backend:

   ```sh
   cd backend
   ./mvnw spring-boot:run
   ```

   On Windows, use `mvnw.cmd spring-boot:run`. Flyway applies database migrations at startup.
5. In another terminal, start the frontend:

   ```sh
   cd frontend
   npm ci
   npm run dev
   ```

Open <http://localhost:5173>; the local API is at <http://localhost:8080>, Swagger at <http://localhost:8080/docs>, and health at <http://localhost:8080/actuator/health>. `VITE_API_BASE_URL`, when set for a separate backend, is public and embedded at frontend build time. Configure a provider in `.env` to use genuine AI support; never put secrets in Vite variables or Git.

## Testing and evaluation

Run the commands from the repository root in separate terminal sessions:

```sh
cd backend
./mvnw clean verify
```

```sh
cd frontend
npm ci
npm run lint
npm run typecheck
npm test
npm run build
```

```sh
cd simulator
npm test
```

Docker is required for backend integration tests. Browser tests use `npm run test:e2e` with a running application and Playwright dependencies. See [testing](docs/TESTING.md) for setup and evaluator workflows. Evaluation actor provisioning is disabled by default and is not idempotent: reconcile a timed-out request before attempting another.

A one-order deployed flow was verified on 2026-12-27. The later 100-order workload failed, so deployed workload acceptance and capacity are not established; see [benchmark evidence](docs/BENCHMARK.md). Do not run load tests against a deployment without explicit authorization and a data-preservation plan.

## Project structure

```text
backend/      API, workers, database migrations, and tests
frontend/     React application and tests
simulator/    HTTP workflow and workload simulator
docs/         Requirements, contracts, design, testing, and status
deployment/   Deployment configurations and operating guides
benchmarks/   Retained workload reports and diagnostic evidence
compose.yaml  Local PostgreSQL and Redis
```

For development guidance, see [engineering](docs/ENGINEERING.md), [frontend](docs/FRONTEND.md), and [project status](docs/PLAN.md). [Requirements](docs/REQUIREMENTS.md) and the [API contract](docs/API_CONTRACT.md) remain authoritative.

## Future enhancements

Potential extensions include traffic-aware routing and ETA, production checkout and refunds, infrastructure scaling, and an automated failover design. These are not claims about current functionality.

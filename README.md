# Acciora

Acciora is a food-delivery orchestration platform built to exercise the hard parts of order fulfillment: concurrent order creation, asynchronous rider dispatch, capacity-safe assignments, signed payment confirmation, live tracking, and AI support grounded in application data.

## What it does

- Customers create idempotent orders and track their status.
- Restaurants accept paid orders and mark preparation complete.
- Riders publish location, receive short-lived offers, and complete assignments.
- PostgreSQL stores authoritative order, payment, assignment, and capacity state. Redis supports location discovery, freshness, dispatch messaging, and tracking fan-out.
- Spring AI can call narrowly scoped, authorized read-only tools. ETA and delay classifications remain deterministic application results.

The backend is a Java/Spring Boot modular monolith. The React/TypeScript frontend uses REST for commands and a bearer-authenticated fetch-based SSE client for tracking. Dispatch is delivered through a PostgreSQL transactional outbox and processed asynchronously using Redis Streams. See [Architecture](docs/ARCHITECTURE.md) for data flow and concurrency details.

## Repository map

```text
backend/       Spring Boot API, workers, Flyway migrations and tests
frontend/      React application and component tests
simulator/     Node.js HTTP workflow and workload simulator
docs/          Requirements, contracts, design, test strategy and status
deployment/    Provider-specific deployment material
benchmarks/    Retained benchmark evidence and diagnostics
compose.yaml   Local PostgreSQL and Redis
```

## Local setup

Prerequisites: Java 25, Node.js 24, npm, Git, Docker and Docker Compose. Docker is required for the PostgreSQL/Redis containers and Testcontainers integration suite. Maven is supplied by the wrapper.

1. Copy `.env.example` to `.env` and set a private random `JWT_SECRET`. The example is local-only; never reuse its webhook key for a deployed environment. Spring Boot does not load arbitrary `.env` files automatically, so export the variables in your shell or IDE before starting the backend.
2. Start local dependencies from the repository root:

   ```sh
   docker compose up -d
   docker compose ps
   ```

3. In a second terminal, export the backend variables from `.env`, then run:

   ```sh
   cd backend
   ./mvnw spring-boot:run
   ```

   On Windows use `mvnw.cmd spring-boot:run`. Flyway applies migrations at startup.
4. In another terminal:

   ```sh
   cd frontend
   npm ci
   npm run dev
   ```

The local UI is at <http://localhost:5173>, the API at <http://localhost:8080>, Swagger UI at <http://localhost:8080/docs>, and health at <http://localhost:8080/actuator/health>. Set `VITE_API_BASE_URL` only when the frontend should call a different backend; it is build-time and public. Both REST and SSE use this configured base URL.

## Configuration

Start with [.env.example](.env.example). Important settings include `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, `REDIS_URL`, `JWT_SECRET`, `PAYMENT_WEBHOOK_SECRET`, `EVAL_ENABLED`, `AI_ENABLED`, `AI_API_KEY`, `AI_MODEL_PROVIDER`, `AI_MODEL`, `CORS_ALLOWED_ORIGINS`, `REDIS_NAMESPACE`, and `DISPATCH_ENABLED`. The backend maps `DISPATCH_ENABLED` to its dispatch-worker condition; the deployed standby's actual setting still requires runtime verification. Never place secrets in Vite variables, source, shell history, reports, or Git.

Evaluation actor provisioning is disabled by default and creates persistent identities when enabled. It is not idempotent: a client timeout may occur after actors were committed. Do not retry a timed-out provisioning request without first reconciling its effects. The simulator does not retry actor generation automatically.

The simulator's `--actor-request-timeout-ms` overrides only actor provisioning and otherwise inherits `--request-timeout-ms`. A longer timeout does not change the evaluator endpoint's non-idempotent behavior.

## Testing

Functional tests and load tests answer different questions. The regular suites verify behavior; simulator campaigns measure workload behavior against actual HTTP endpoints. Passing functional tests does not establish deployed capacity.

```sh
cd backend
./mvnw clean verify

cd ../frontend
npm run lint
npm run typecheck
npm test
npm run build

cd ../simulator
npm test
```

Backend integration tests need Docker. Browser tests use `npm run test:e2e` when the local application and browser dependencies are available. Detailed layers, concurrency scenarios, workload presets, acceptance gates, and safe simulator operation are in [Testing](docs/TESTING.md).

To run a simulator workload, use a disposable or explicitly approved environment, set `PAYMENT_WEBHOOK_SECRET` in the process environment, and pass `--allow-remote` for a non-local target. See [Testing](docs/TESTING.md#17-load-and-evaluation-scenarios) and `simulator/run.js` for supported flags. Never point a campaign at production without explicit authorization and a data-preservation plan.

## API

The mandatory paths include `POST /api/orders`, `POST /api/orders/{id}/status`, `GET /api/orders/{id}`, `GET /api/orders/{id}/track`, rider location and offer endpoints, the signed payment webhook, evaluation actor provisioning, and `POST /api/support/ask`. Full authentication, payload, error, webhook-signature, SSE, and evaluator contracts are in [API_CONTRACT.md](docs/API_CONTRACT.md). A running backend serves OpenAPI at `/docs` and `/v3/api-docs`.

## Deployed services and current verification

- Frontend: <https://acciora.vercel.app>
- Primary backend: <https://acciora-api.go.altare.global>
- API docs: <https://acciora-api.go.altare.global/docs>
- Readiness: <https://acciora-api.go.altare.global/actuator/health/readiness>
- Intended standby backend: <https://acciora-backend.onrender.com> (manual fallback only; dispatch-worker state is unverified)
- Source: <https://github.com/Amit-Saw/Acciora>

As verified on 2026-12-27, the deployed Vercel bundle targets Altare and contains no Render API URL. Altare was running release `6be1d7247caf3ee13d086f615fa904913b232ec5`, with dispatch enabled. Render was reported as configured with `DISPATCH_ENABLED=false`; the backend maps this setting to the dispatch-worker condition. The live standby's effective setting and inactivity still require runtime verification. A one-order deployed end-to-end flow completed DELIVERED/PAID, including idempotency replay, signed payment, timely offer acceptance, capacity release, SSE/ETA, and a real Groq tool call.

The subsequent single 100-order Altare workload **failed**: 71/100 deliveries, 12,515 recorded HTTP 502s, 156 missed heartbeat deadlines, and zero simulator integrity violations. Altare became unavailable during/after the run and was manually restored; readiness later returned 200. The reason for the provider power event is unknown. A separate 200-order workload had already failed on Dec 26; no further 200- or 300-order workload was run after the final 100-order failure. These observations are dated evidence, not a claim of current live health or production capacity. See [Benchmark](docs/BENCHMARK.md), [Root-cause analysis](docs/ROOT_CAUSE_ANALYSIS.md), and the concise [Plan/status record](docs/PLAN.md).

Altare is primary and Render is intended as a manual standby; there is no automatic failover. Verify Render's effective dispatch setting and inactivity before relying on it for rollback. Do not switch routing, start/stop workers, restart infrastructure, or run another workload without the required owner authorization. Deployment configuration and manual rollback boundaries are in [deployment/altare/README.md](deployment/altare/README.md).

## Known limitations

- The 100-order campaign did not meet its delivery, HTTP reliability, heartbeat, or duration gates; larger official workloads remain unverified in this final acceptance.
- The cause of Altare's sandbox power event is unknown. Current CPU readings cannot establish historical load or the stop cause.
- ETA is an approximate Haversine/road-factor estimate, not live routing or traffic guidance.
- The webhook confirms a signed test payment event; Acciora does not integrate checkout, settlement, or refunds.
- AI answers depend on provider availability and are explicitly distinguished from deterministic fallback responses.
- Historical benchmark files represent distinct environments and runs; do not combine them into a current acceptance claim.

## Documentation guide

| Document | Responsibility |
|---|---|
| [Requirements](docs/REQUIREMENTS.md) | Approved behavior and evaluation requirements |
| [Architecture](docs/ARCHITECTURE.md) | Components, persistence, messaging and concurrency |
| [API contract](docs/API_CONTRACT.md) | External HTTP and SSE contracts |
| [Engineering](docs/ENGINEERING.md) | Dependencies, security, configuration and Git conventions |
| [Testing](docs/TESTING.md) | Test layers, commands and workload acceptance |
| [Frontend](docs/FRONTEND.md) | Frontend structure and user journeys |
| [Benchmark](docs/BENCHMARK.md) | Workload evidence and measurement limits |
| [Root-cause analysis](docs/ROOT_CAUSE_ANALYSIS.md) | Evidence-backed incident analysis |
| [Plan](docs/PLAN.md) | Current status and significant milestones |
| [Agent instructions](AGENTS.md) | Repository safety and coding-agent workflow |

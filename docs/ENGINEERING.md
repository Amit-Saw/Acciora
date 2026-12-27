
# Acciora — Engineering Standards and Development Practices

## 1. Document Authority

This document governs how Acciora is developed, maintained, tested, built, and deployed.

| Document | Authoritative responsibility |
|---|---|
| AGENTS.md | Agent behavior and execution instructions |
| REQUIREMENTS.md | Business requirements |
| ARCHITECTURE.md | Technical architecture and persistence |
| API_CONTRACT.md | External interfaces |
| ENGINEERING.md | Engineering standards and infrastructure |
| TESTING.md | Testing strategy and quality verification |
| FRONTEND.md | Frontend implementation |
| PLAN.md | Current status and future work |

Do not duplicate requirements across documents.

When a specification changes, update its authoritative document and only the references directly affected by that change.

---

## 2. Engineering Priorities

Apply the following priorities in descending order:

1. Mandatory evaluation compatibility.
2. Business correctness and data integrity.
3. Security and authorization.
4. Automated verification.
5. Maintainability and readability.
6. Reliability and performance.
7. User experience.
8. Optional enhancements.

Do not sacrifice a higher priority to improve a lower priority.

The project is backend-first. Frontend development must not delay mandatory backend functionality.

Avoid both underengineering critical workflows and overengineering simple functionality.

---

## 3. Technology Baseline

### 3.1 Backend

| Technology | Selected baseline |
|---|---|
| Java | 25 LTS |
| Spring Boot | 4.1.4, provisional |
| Spring Framework | Spring Boot managed |
| Spring Security | Spring Boot managed |
| Spring Data JPA | Spring Boot managed |
| Hibernate | Spring Boot managed |
| Spring AI | 2.0.4, provisional |
| SpringDoc OpenAPI | 3.2.1, provisional |
| Maven Wrapper | 3.9.16, provisional |
| PostgreSQL | 17.x |
| Redis | 8.2.x |
| Flyway | Spring Boot managed |
| Jackson | Spring Boot managed |
| Micrometer | Spring Boot managed |
| JUnit | Compatible BOM-managed version |
| Mockito | Compatible BOM-managed version |
| Testcontainers | Compatible 2.x version |
| JaCoCo | Java 25-compatible release |

### 3.2 Frontend and Tooling

| Technology | Selected baseline |
|---|---|
| Node.js | 24 LTS |
| npm | 11.x |
| React | 19.x |
| TypeScript | 5.9.x or verified compatible release |
| Vite | 8.x, provisional |
| Tailwind CSS | 4.x |
| Leaflet | 1.9.x |
| React Leaflet | 5.x |
| TanStack Query | Compatible stable release |
| Vitest | 4.x |
| Playwright | Compatible stable release |
| ESLint | Compatible stable release |
| Prettier | Compatible stable release |
| k6 | Compatible stable release |

### 3.3 Local Environment

Known development environment:

- Windows with WSL2.
- Java 25.0.3.
- Node.js 24.24.0.
- npm 11.21.3.
- Docker Engine 27.4.0.
- Docker Compose 2.31.0.
- Git 2.47.0.
- The backend includes the Maven Wrapper.

Docker Engine availability has been observed.

Successful container execution must still be verified before declaring infrastructure readiness.

### 3.4 Dependency Verification Gate

The versions above are selected baselines, not proof of runtime compatibility.

Before implementing application features:

- Confirm exact artifacts exist in official repositories.
- Verify Spring Boot and Spring AI compatibility.
- Verify SpringDoc compatibility with the selected Spring Boot release.
- Verify Java 25 compilation and test execution.
- Verify JaCoCo supports Java 25 class files.
- Verify Testcontainers can start PostgreSQL and Redis.
- Verify frontend peer dependencies.
- Verify the AI provider and configured model are accessible.
- Execute a minimal backend startup and frontend build.

Do not silently downgrade or replace major technologies.

If an exact version is unavailable, select the nearest supported compatible release and document the reason.

---

## 4. Dependency Management

### 4.1 Maven

Use Maven Wrapper for all backend build operations.

Commit:

- pom.xml
- mvnw
- mvnw.cmd
- .mvn/wrapper configuration

Use the Spring Boot dependency management BOM.

Import the compatible Spring AI BOM when required.

Do not manually override managed dependencies without a demonstrated compatibility or security requirement.

Use Maven Enforcer where useful to verify Java and Maven requirements.

### 4.2 Backend Dependency Scope

Include dependencies only when required:

- Spring MVC.
- Spring Security.
- OAuth2 resource server and JWT support.
- Bean Validation.
- Spring Data JPA.
- PostgreSQL JDBC driver.
- Flyway and PostgreSQL migration support.
- Spring Data Redis.
- Spring Boot Actuator.
- Spring AI provider integration.
- SpringDoc OpenAPI.
- Testing dependencies.
- Testcontainers.
- JaCoCo.

Do not introduce WebFlux merely to implement SSE.

Do not introduce Kafka, RabbitMQ, Elasticsearch, or additional databases without approval.

### 4.3 Frontend Dependencies

Commit package.json and package-lock.json.

Use npm ci for reproducible installations.

Do not mix npm, Yarn, and pnpm lockfiles.

Prefer existing dependencies over adding libraries for trivial utilities.

Do not use large component frameworks unless justified by FRONTEND.md.

### 4.4 Dependency Security

- Review dependency changes before installation.
- Avoid abandoned or unmaintained packages.
- Investigate significant vulnerability reports.
- Do not run npm audit fix --force blindly.
- Do not introduce snapshot or release-candidate dependencies without approval.
- Never suppress compatibility failures merely to obtain a successful build.

---

## 5. Code Organization

Follow the package structure defined in ARCHITECTURE.md.

### 5.1 Layer Responsibilities

| Layer | Responsibility |
|---|---|
| Controller | HTTP input, validation, response mapping |
| Application service | Business workflow coordination |
| Domain policy | Business rules and invariants |
| Repository | Persistence and query operations |
| Infrastructure adapter | Redis, messaging, AI and external systems |
| DTO | Explicit data transfer contracts |
| Configuration | Framework and environment configuration |

Controllers must remain thin.

Repositories must not contain unrelated business workflows.

Domain policies must not depend on HTTP objects.

Do not return persistence entities directly from controllers.

### 5.2 Naming Conventions

| Component | Convention |
|---|---|
| Java classes | PascalCase |
| Java methods and fields | camelCase |
| Constants | UPPER_SNAKE_CASE |
| Packages | lowercase |
| Controllers | OrderController |
| Application services | OrderService |
| Query services | OrderQueryService |
| Repositories | OrderRepository |
| Request DTOs | CreateOrderRequest |
| Response DTOs | OrderResponse |
| Policies | OrderTransitionPolicy |
| Unit tests | OrderTransitionPolicyTest |
| Integration tests | OrderRepositoryIT |
| Database tables | snake_case |
| API fields | snake_case |

Names must communicate intent.

Avoid generic names such as Manager, Processor, Helper, Data, or Utils unless their responsibilities are genuinely clear.

### 5.3 File Organization

- Prefer one primary public Java type per file.
- Keep closely related functionality within its feature module.
- Avoid unrelated classes inside shared packages.
- Extract classes when responsibilities become distinct.
- Do not split coherent functionality merely to satisfy arbitrary line limits.
- Do not create empty packages for hypothetical future functionality.

---

## 6. SOLID Principles

Apply SOLID pragmatically rather than mechanically.

### 6.1 Single Responsibility Principle

A component should have one coherent reason to change.

Examples:

- OrderTransitionPolicy validates lifecycle transitions.
- PaymentSignatureVerifier verifies webhook signatures.
- RiderCandidateSelector selects eligible candidates.
- EtaCalculator calculates delivery estimates.
- DispatchWorker coordinates background processing.

Do not combine HTTP handling, SQL queries, Redis commands, and business validation inside one class.

### 6.2 Open/Closed Principle

Introduce extension points when multiple implementations are genuinely required.

Suitable examples:

- Alternative dispatch ranking strategies.
- AI provider adapters.
- Configurable delay classification policies.

Do not create strategy interfaces for every simple conditional statement.

### 6.3 Liskov Substitution Principle

Implementations of an interface must preserve its behavioral contract.

A replacement location repository must preserve freshness and coordinate semantics.

A replacement dispatch publisher must preserve documented delivery behavior.

Do not create implementations that silently ignore required operations.

### 6.4 Interface Segregation Principle

Use narrowly scoped interfaces.

Prefer:

- RiderLocationReader.
- RiderLocationWriter.
- DispatchPublisher.

Avoid a single infrastructure interface exposing every Redis operation.

Consumers should depend only on operations they require.

### 6.5 Dependency Inversion Principle

Application workflows should depend on meaningful abstractions at external-system boundaries.

Examples:

- Clock.
- RiderLocationStore.
- DispatchMessagePublisher.
- AiSupportGateway.

Use constructor injection.

Do not access static global service instances.

Do not create interfaces for every concrete service solely to satisfy a design principle.

---

## 7. Clean Code Standards

### 7.1 General Rules

- Prefer readable code over clever code.
- Keep methods focused on a coherent operation.
- Use descriptive names.
- Prefer explicit business terminology.
- Avoid unnecessary nested conditionals.
- Use guard clauses where appropriate.
- Avoid boolean parameters with unclear meaning.
- Avoid duplicated business rules.
- Remove unused code and imports.
- Avoid premature abstractions.

### 7.2 KISS, DRY and YAGNI

KISS:

- Use the simplest implementation preserving all requirements.
- Prefer ordinary Spring components over custom frameworks.

DRY:

- Centralize repeated business rules.
- Do not extract unrelated code merely because it looks similar.

YAGNI:

- Do not implement hypothetical future requirements.
- Do not build microservices, generalized workflow engines, or plugin systems without a current need.

### 7.3 Comments and Documentation

Comments should explain:

- Non-obvious concurrency guarantees.
- Transaction boundaries.
- Business invariants.
- External compatibility constraints.
- Important failure recovery behavior.

Do not write comments that merely repeat the code.

Avoid leaving outdated commented-out implementations.

Use TODO comments only when associated with an identifiable pending task.

### 7.4 Java Language Usage

- Use records for immutable DTOs where appropriate.
- Use enums for finite domain states.
- Use BigDecimal for money.
- Use Instant for UTC timestamps.
- Use injected Clock for time-dependent business logic.
- Use Optional primarily for return values where absence is meaningful.
- Avoid unchecked casts.
- Avoid raw generic types.
- Avoid unnecessary reflection.
- Do not use preview language features without approval.
- Use streams when they improve readability.
- Prefer ordinary loops for complex stateful workflows.

### 7.5 Lombok

Lombok is not required.

Prefer records, explicit constructors, and standard Java features.

Do not use Lombok @Data on JPA entities because generated equality, string representation, and setters may introduce unintended behavior.

If Lombok is introduced, verify Java 25 compatibility.

---

## 8. Spring Boot Standards

### 8.1 Dependency Injection

Use constructor injection.

Do not use field injection.

Dependencies should be explicit and testable.

Circular dependencies indicate a design issue and must not be resolved by enabling circular references globally.

### 8.2 Configuration

Use typed @ConfigurationProperties for related configuration values.

Validate required configuration during startup.

Do not scatter identical @Value declarations across unrelated classes.

Separate application configuration from business logic.

### 8.3 Validation

Use Bean Validation for structural input validation.

Use domain policies for business validation.

Database constraints provide final persistence-level protection.

Do not rely exclusively on frontend validation.

### 8.4 Transactions

Follow transaction and lock-order rules in ARCHITECTURE.md.

- Define transactions at application-service boundaries.
- Keep transactions short.
- Avoid external calls inside transactions where possible.
- Avoid transactional self-invocation.
- Do not use REQUIRES_NEW casually.
- Do not swallow exceptions that should cause rollback.
- Do not acknowledge success before durable completion.

### 8.5 JPA and Hibernate

- Disable Open Session in View.
- Use schema validation rather than automatic schema updates.
- Prefer explicit fetch plans.
- Avoid accidental N+1 queries.
- Avoid unrestricted findAll operations.
- Do not use CascadeType.ALL indiscriminately.
- Avoid unnecessary bidirectional relationships.
- Define entity equality carefully.
- Do not expose lazy-loading proxies through API responses.

### 8.6 Background Workers

- Use bounded executors.
- Use explicit worker configuration.
- Prevent unbounded task submission.
- Handle interrupted execution correctly.
- Recover durable unfinished work.
- Support graceful shutdown.
- Do not use Thread.sleep as the primary scheduling mechanism.
- Do not execute rider dispatch synchronously from HTTP controllers.

---

## 9. Security Engineering

### 9.1 Authentication

Use Spring Security and signed JWT access tokens.

Proposed baseline:

| Property | Default |
|---|---|
| Signing algorithm | HS256 |
| Signing key | At least 256 bits of random key material |
| Token lifetime | 30 minutes |
| Issuer | acciora |
| Password hashing | Argon2id |
| Public registration | CUSTOMER only |

Verify password hashing dependencies during initialization.

Tune hashing parameters against deployment resources.

Evaluation actor provisioning may use unusable random credentials and directly issued valid tokens to avoid unnecessary bulk password hashing.

Never weaken normal user password hashing to improve simulator throughput.

### 9.2 Authorization

- Enforce endpoint-level role restrictions.
- Enforce resource ownership inside application services.
- Never trust actor identifiers supplied by clients without verification.
- Do not allow administrators to bypass business invariants.
- Apply authorization independently to AI tools and SSE connections.
- Test cross-user and cross-role access attempts.

### 9.3 Input Security

- Use parameterized database queries.
- Validate UUIDs and enum values.
- Reject malformed coordinates and non-finite numbers.
- Bound request sizes and collection lengths.
- Prevent unrestricted sort-field selection.
- Escape untrusted frontend content.
- Do not render raw AI-generated HTML.

### 9.4 Secret Management

Never commit:

- Actual .env files.
- JWT signing keys.
- Database passwords.
- Redis credentials.
- AI provider API keys.
- Real payment credentials.
- Access tokens.

Commit .env.example containing variable names and safe placeholders.

The published evaluator webhook secret is a test fixture, not a production credential.

Do not reuse it outside the evaluation environment.

### 9.5 AI Security

- Treat model input and output as untrusted.
- Do not expose unrestricted database access to the model.
- Do not provide write-capable tools unless explicitly approved.
- Enforce tool authorization independently of prompts.
- Bound tool invocation count and request duration.
- Do not send unnecessary personal information to the provider.
- Prevent prompt injection from bypassing resource restrictions.
- Do not log complete prompts containing sensitive order information.

### 9.6 Browser Security

- Use configured CORS origins.
- Do not use wildcard credentialed CORS.
- Use HTTPS for deployed environments.
- Do not place JWTs in URLs.
- Prefer in-memory access token storage.
- Clear authenticated frontend state on logout.
- Document the requirement to authenticate again after a page reload if no refresh mechanism exists.

Do not introduce refresh-token infrastructure unless required.

---

## 10. Configuration and Environment Variables

Use consistent names across:

- Spring configuration.
- Docker Compose.
- CI workflows.
- Deployment configuration.
- README.
- .env.example.

### 10.1 Required Backend Configuration

| Variable | Purpose |
|---|---|
| SPRING_PROFILES_ACTIVE | Runtime profile |
| SERVER_PORT | HTTP server port |
| DATABASE_URL | PostgreSQL JDBC URL |
| DATABASE_USERNAME | Database username |
| DATABASE_PASSWORD | Database password |
| REDIS_URL | Redis connection URI |
| JWT_SECRET | JWT signing key |
| JWT_ISSUER | Token issuer |
| JWT_EXPIRATION_SECONDS | Access token lifetime |
| CORS_ALLOWED_ORIGINS | Permitted frontend origins |
| PAYMENT_WEBHOOK_SECRET | Webhook signing secret |
| PAYMENT_WEBHOOK_TOLERANCE_SECONDS | Signature timestamp tolerance |
| EVAL_ENABLED | Enable evaluation actor provisioning |
| AI_ENABLED | Enable real AI provider integration |
| AI_API_KEY | Provider credential |
| AI_MODEL_PROVIDER | Spring AI chat provider selection (`openai` for Groq/OpenAI-compatible, `google-genai` for Google) |
| AI_MODEL | Configured model identifier |
| AI_BASE_URL | OpenAI-compatible endpoint base URL (defaults to Groq) |
| AI_REPLAY_REASONING_CONTENT | Replay reasoning content to OpenAI-compatible endpoints (must be `false` for Groq, which rejects replayed `reasoning_content` on tool-call messages) |

### 10.2 Dispatch and Tracking Configuration

| Variable | Default |
|---|---|
| DISPATCH_ENABLED | true |
| DISPATCH_RADIUS_KM | 5 |
| DISPATCH_WORKER_CONCURRENCY | 4 |
| DISPATCH_OFFER_TTL_SECONDS | 30 |
| DISPATCH_JOB_LEASE_SECONDS | 30 |
| DISPATCH_RECOVERY_INTERVAL_MS | 2000 |
| DISPATCH_EXPIRATION_INTERVAL_MS | 500 |
| DISPATCH_MAX_RETRY_SECONDS | 30 |
| RIDER_OFFLINE_THRESHOLD_SECONDS | 60 |
| OUTBOX_POLL_INTERVAL_MS | 250 |
| OUTBOX_BATCH_SIZE | 100 |
| OUTBOX_LEASE_SECONDS | 30 |
| SSE_HEARTBEAT_SECONDS | 15 |
| SSE_TIMEOUT_SECONDS | 300 |
| ETA_AVERAGE_SPEED_KMH | 25 |
| ETA_ROAD_FACTOR | 1.25 |
| ETA_PREPARATION_MINUTES | 15 |
| ETA_PICKUP_BUFFER_MINUTES | 2 |
| AI_TIMEOUT_SECONDS | 20 |
| AI_MAX_TOOL_CALLS | 6 |

These values are initial defaults.

Mandatory evaluator timing requirements must not be changed merely to improve test results.

### 10.3 Frontend Configuration

| Variable | Purpose |
|---|---|
| VITE_API_BASE_URL | Backend base URL |

All VITE-prefixed values are publicly visible.

Never store secrets in frontend environment variables.

For the local Vite development proxy, `VITE_DEV_API_TARGET` can override the default backend target `http://localhost:8080`; it is read by the Vite server configuration.

### 10.4 Runtime Profiles

| Profile | Purpose |
|---|---|
| local | Local development |
| test | Isolated automated testing |
| eval | Deployed hackathon evaluation |
| prod | Ordinary production configuration if required |

Evaluation mode must remain disabled by default.

Test profiles must never connect to deployed databases.

The deployed evaluator environment must enable the required hooks.

### 10.5 Configuration Loading

Spring Boot does not automatically load arbitrary .env files.

Choose and document one explicit mechanism:

- IDE environment configuration.
- Shell environment variables.
- Docker Compose env_file.
- Explicit supported Spring configuration import.

Do not assume .env.example is loaded at runtime.

---

## 11. Database Engineering

Follow the schema and transaction design in ARCHITECTURE.md.

### 11.1 Flyway Migrations

Migration files belong in:

    backend/src/main/resources/db/migration/

Naming convention:

    V1__initial_schema.sql
    V2__order_lifecycle.sql
    V3__dispatch_tables.sql

Rules:

- Use incremental migrations.
- Never edit an already deployed migration casually.
- Add corrective migrations for applied schema changes.
- Verify migrations against real PostgreSQL.
- Keep seed data separate from mandatory schema changes.
- Do not use Hibernate ddl-auto=update.
- Do not disable constraints to make tests pass.

### 11.2 Query Engineering

- Index actual access patterns.
- Use pagination for large collections.
- Use projections for read-only summaries where useful.
- Avoid per-record queries inside dispatch loops.
- Use explicit row locking for critical workflows.
- Inspect slow queries before introducing caching.
- Use database constraints to enforce durable invariants.

### 11.3 Data Safety

Never execute destructive commands against deployed data without approval.

Examples:

- DROP DATABASE.
- TRUNCATE.
- Flyway clean.
- Unbounded DELETE.
- Destructive schema resets.

Automated tests may reset their own isolated containers.

Simulator cleanup must target only its own generated data.

---

## 12. Redis and Messaging Engineering

- Use explicit key namespaces.
- Use predictable serialization.
- Configure bounded connection and command timeouts.
- Avoid blocking Redis operations on HTTP request threads.
- Use dedicated connections or executors for blocking stream reads.
- Use atomic scripts for multi-key location updates.
- Do not use KEYS for operational scanning.
- Bound stream retention without removing required pending entries.
- Recover pending stream messages.
- Treat message delivery as at-least-once.
- Preserve PostgreSQL as the authoritative source.

Do not claim exactly-once processing.

Idempotent consumers and database constraints provide business-level duplicate protection.

---

## 13. Logging and Observability

### 13.1 Logging

Use SLF4J with Spring Boot's configured logging implementation.

| Level | Usage |
|---|---|
| ERROR | Unexpected failure requiring investigation |
| WARN | Recoverable abnormal condition |
| INFO | Important lifecycle and operational events |
| DEBUG | Detailed diagnostic information |
| TRACE | Temporary low-level investigation |

Include correlation identifiers where appropriate.

Do not log every five-second rider update at INFO level.

### 13.2 Sensitive Data

Redact:

- Authorization headers.
- Passwords.
- API keys.
- Webhook signatures.
- Database credentials.
- Unnecessary customer addresses.
- Full AI prompts containing private information.

Do not expose stack traces in API responses.

### 13.3 Metrics

Use the metrics identified in ARCHITECTURE.md.

Keep metric labels low-cardinality.

Do not use individual order or rider identifiers as metric labels.

Expose public health information without sensitive infrastructure details.

---

## 14. Performance Engineering

### 14.1 General Rules

Optimize measured bottlenecks rather than hypothetical ones.

Mandatory correctness takes precedence over throughput improvements.

Use load tests before claiming scalability.

### 14.2 Initial Runtime Limits

| Resource | Initial configuration |
|---|---|
| Database connection pool | 15 (configurable with `DB_POOL_MAX_SIZE`) |
| Dispatch workers | 4 |
| Outbox batch | 100 |
| Redis stream read batch | 20 |
| Ordinary API page size | Maximum 100 |
| SSE client queues | Bounded |
| AI request duration | Bounded |
| Worker retry attempts | Bounded per processing cycle |

Tune based on measured resource usage.

Do not configure excessive database pools for small managed database plans.

### 14.3 Location Throughput

The location pipeline must avoid:

- PostgreSQL writes for every heartbeat.
- Unnecessary authentication-related database queries where safely avoidable.
- Global scans of riders.
- One thread per location event.
- Unbounded tracking event queues.
- Repeated serialization of unrelated order data.

### 14.4 Virtual Threads

Java 25 supports virtual threads.

They may be enabled after compatibility verification.

Virtual threads do not eliminate database connection limits, Redis limits, lock contention, or external provider constraints.

Do not enable them merely for marketing claims.

---

## 15. Git Workflow

### 15.1 Repository

Maintain a single Git repository for Acciora.

Use main as the stable integration branch.

Use short-lived feature branches when they improve isolation.

Do not introduce release branches, mandatory tags, or complex GitFlow procedures.

### 15.2 Requirement-Level TDD Workflow

```mermaid
flowchart TD
    A[Select one requirement] --> B[Read relevant specifications]
    B --> C[Write failing tests]
    C --> D[Verify RED]
    D --> E[Implement minimum correct solution]
    E --> F[Verify GREEN]
    F --> G[Refactor]
    G --> H[Run requirement and regression tests]
    H --> I{Quality gates pass?}
    I -- No --> E
    I -- Yes --> J[Review complete diff]
    J --> K[Commit requirement]
    K --> L[Push verified changes]
```

RED, GREEN, and REFACTOR are development stages.

They are not separate mandatory commits.

Commit and push only after the entire selected requirement is verified.

### 15.3 Commit Granularity

A commit should represent one coherent completed requirement or tightly related requirement group.

Examples:

    feat(auth): implement JWT authentication and role authorization
    feat(order): implement idempotent order creation
    feat(payment): verify signed payment webhooks
    feat(dispatch): enforce atomic rider offer acceptance
    feat(tracking): implement authenticated SSE tracking
    fix(dispatch): recover expired worker leases
    test(simulator): verify concurrent assignment invariants
    docs(readme): document local setup and evaluation workflow

Do not commit:

- Individual imports.
- Every generated DTO.
- Every failing test.
- Minor formatting corrections separately.
- Incomplete implementation checkpoints.
- Broken builds.

### 15.4 Pre-Commit Verification

Before committing:

- Confirm selected requirement acceptance criteria.
- Confirm relevant RED and GREEN evidence.
- Run required tests and regression checks.
- Review git diff.
- Review staged files.
- Check for secrets.
- Check for unrelated modifications.
- Update PLAN.md progress.
- Ensure documentation remains accurate.

Do not stage unrelated user changes.

### 15.5 Git Safety

Do not execute without explicit approval:

- git reset --hard
- git clean -fd
- git push --force
- Destructive branch deletion.
- Rewriting published history.
- Reverting unrelated user changes.

Inspect git status before modifying the repository.

Never assume an existing modification belongs to the agent.

### 15.6 Push Policy

Push verified requirement-level commits to the configured remote.

Do not push when tests are failing.

Do not claim a successful push until Git confirms it.

If authentication, connectivity, or branch protection blocks a push, report the blocker without fabricating success.

---

## 16. Agent Execution Discipline

For every implementation task:

1. Read AGENTS.md.
2. Read the current task in PLAN.md.
3. Read only relevant specification sections.
4. Inspect affected source files and tests.
5. Identify dependencies and acceptance criteria.
6. Implement through TDD.
7. Verify the complete requirement.
8. Review the diff.
9. Update progress.
10. Commit and push.

Do not reread all documentation for every minor modification.

Do not repeatedly regenerate existing files.

Do not replace working implementations merely to apply personal coding preferences.

Use targeted searches to locate relevant symbols and requirement identifiers.

Do not expand scope without a documented reason.

If an existing implementation contradicts the specification, investigate before modifying either.

---

## 17. Build and Quality Commands

### 17.1 Backend

Windows:

```bat
cd backend
mvnw.cmd clean verify
```

Linux or CI:

```bash
cd backend
./mvnw clean verify
```

The verify lifecycle must execute configured unit tests, integration tests, and coverage verification.

A successful compilation alone is insufficient.

### 17.2 Frontend

```bash
cd frontend
npm ci
npm run lint
npm run typecheck
npm test
npm run build
```

Define these scripts consistently in package.json.

### 17.3 Infrastructure

```bash
docker info
docker compose config
docker compose up -d
docker compose ps
```

Inspect dependency health before starting integration tests.

Do not remove unrelated Docker containers or images.

---

## 18. Continuous Integration

Use GitHub Actions.

Keep CI simple and focused on actual quality gates.

### 18.1 Backend Job

- Checkout repository.
- Configure Java 25.
- Cache Maven dependencies.
- Verify Maven Wrapper.
- Run Maven clean verify.
- Execute real integration tests using Testcontainers.
- Generate coverage results.
- Enforce configured coverage thresholds.

### 18.2 Frontend Job

- Checkout repository.
- Configure Node.js 24.
- Cache npm dependencies.
- Run npm ci.
- Run ESLint.
- Run TypeScript checks.
- Run Vitest.
- Build frontend.

### 18.3 CI Rules

- Trigger on relevant pushes and pull requests.
- Do not require live AI credentials for ordinary CI.
- Use isolated test infrastructure.
- Do not connect CI tests to deployed databases.
- Do not disable failing tests to obtain green CI.
- Preserve useful test reports on failure.
- Avoid unnecessary CI jobs and release automation.

Live AI and deployed smoke tests may run separately when credentials are available.

---

## 19. Deployment Architecture

| Component | Deployment |
|---|---|
| Frontend | Vercel |
| Primary backend and Redis | Altare native sandbox |
| Standby backend | Render, manual rollback |
| PostgreSQL | Neon |
| AI | Configured Spring AI provider |

See the [deployment guide](../deployment/altare/README.md) for current operational boundaries and dated verification. Render is not automatic failover; its inactive worker state must be verified.

### 19.1 Deployment Prerequisites

- Backend image builds successfully.
- Frontend production build succeeds.
- Database migrations pass.
- Redis supports required commands.
- Environment variables are configured.
- JWT signing key is valid.
- Evaluation webhook secret is configured.
- AI model is accessible.
- CORS origins are correct.
- SSE works through the hosting proxy.
- Background workers remain operational.

### 19.2 Deployment Sequence

```mermaid
flowchart LR
    A[Verified code] --> B[Provision database and Redis]
    B --> C[Configure backend environment]
    C --> D[Deploy backend]
    D --> E[Verify migrations and health]
    E --> F[Deploy frontend]
    F --> G[Run deployed smoke tests]
    G --> H[Run evaluation simulator]
```

### 19.3 Hosting Precautions

Free-tier hosting may introduce:

- Cold starts.
- Sleeping background workers.
- Limited memory.
- Database connection limits.
- Redis connection limits.
- SSE connection termination.
- AI provider rate limits.

Do not claim deployment readiness until these constraints have been tested.

Do not use artificial keep-alive mechanisms that violate provider policies.

### 19.4 Evaluation Environment

Enable:

    EVAL_ENABLED=true

Configure the mandatory evaluator webhook secret.

Verify public access to /docs.

Use real PostgreSQL, Redis, dispatch workers, and AI integration.

Do not expose ordinary production data through the evaluation environment.

---

## 20. Engineering Definition of Done

A requirement is complete only when:

- Its acceptance criteria are satisfied.
- Relevant tests pass.
- Required integration tests use real infrastructure.
- No known critical security or integrity defects remain.
- API behavior matches API_CONTRACT.md.
- Architecture constraints are preserved.
- Code is readable and maintainable.
- No unnecessary dependencies are introduced.
- Regression tests pass.
- Progress is recorded in PLAN.md.
- The complete verified requirement is committed and pushed.

Do not confuse implementation completion with verification completion.

Deployment-dependent requirements remain pending until deployed verification succeeds.

---

## 21. Final Engineering Directive

Build Acciora as a disciplined, maintainable backend-first application.

Use established Spring and Java capabilities before introducing custom infrastructure.

Apply SOLID, clean code, security, and TDD where they improve actual correctness.

Protect durable invariants through transactions and database constraints.

Keep documentation authoritative and non-redundant.

Make coherent requirement-level commits only after verification.

Never fabricate test results, deployment status, performance measurements, or implementation progress.

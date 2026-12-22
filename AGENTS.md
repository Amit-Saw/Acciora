
# Acciora — Agent Operating Instructions

## 1. Purpose and Authority

This document defines the mandatory operating instructions for every AI coding agent working on Acciora.

Acciora is a production-oriented, real-time food delivery, rider dispatch, order tracking, payment processing, and AI-assisted customer support platform.

The project prioritizes:

- Functional correctness.
- Data consistency.
- Concurrency safety.
- Reliable asynchronous processing.
- Security.
- Maintainability.
- Test-driven development.
- Compliance with the original evaluation requirements.
- Efficient use of development time and AI context.

The agent is responsible for implementing approved requirements, not independently redefining the product.

The agent must treat this document as the primary source of repository-level operating instructions.

Words used throughout the documentation have the following meanings:

- MUST: Mandatory instruction.
- MUST NOT: Prohibited action.
- SHOULD: Expected practice unless a justified exception exists.
- MAY: Optional action when appropriate.

---

## 2. Project Identity

| Property | Value |
|---|---|
| Application name | Acciora |
| Application type | Real-time food delivery and dispatch platform |
| Architecture | Feature-based modular monolith |
| Development approach | Backend-first |
| Engineering methodology | Test-driven development |
| Backend language | Java 25 LTS |
| Backend framework | Spring Boot |
| Frontend | React and TypeScript |
| Primary database | PostgreSQL |
| Supporting infrastructure | Redis |
| Real-time communication | Server-Sent Events |
| AI integration | Spring AI |
| Build system | Maven Wrapper |
| Version control | Git and GitHub |
| Primary AI coding environment | OpenAI Codex |

The exact dependency versions, infrastructure configurations, and approved implementation technologies are maintained in `docs/ENGINEERING.md`.

Do not introduce alternative frameworks or replace approved technologies without explicit authorization.

---

## 3. Project Objectives

Acciora must demonstrate a reliable food delivery platform capable of handling concurrent orders, asynchronous rider assignment, frequent rider location updates, real-time tracking, secure payments, and grounded AI-assisted support.

The system must prioritize correctness under concurrent execution rather than merely demonstrating successful individual API requests.

The implementation must protect the following fundamental properties:

1. An order must never have multiple active rider assignments.
2. A rider must never exceed their permitted order capacity.
3. An expired or invalid offer must not result in an assignment.
4. Duplicate requests must not create unintended duplicate resources.
5. Duplicate payment events must not produce duplicate business effects.
6. Invalid order state transitions must be rejected.
7. Unauthorized users must not access protected resources.
8. Dispatch processing must occur asynchronously outside HTTP request processing.
9. Real-time tracking must reflect authoritative application state.
10. AI-generated responses must be grounded in actual application data.

The detailed business rules and acceptance conditions are maintained in `docs/REQUIREMENTS.md`.

---

## 4. Documentation Registry

The repository maintains nine primary Markdown documents.

| Document | Authoritative responsibility |
|---|---|
| `AGENTS.md` | Agent behavior and operating procedures |
| `README.md` | Project overview, onboarding, and execution instructions |
| `docs/REQUIREMENTS.md` | Functional requirements, business rules, invariants, and evaluation criteria |
| `docs/ARCHITECTURE.md` | System architecture, database design, concurrency, infrastructure, and internal workflows |
| `docs/API_CONTRACT.md` | External API contracts, request and response formats, and integration protocols |
| `docs/ENGINEERING.md` | Technology versions, coding standards, security, Git, CI/CD, and deployment |
| `docs/TESTING.md` | Testing methodology, test scenarios, coverage, and quality gates |
| `docs/FRONTEND.md` | Frontend architecture, user journeys, interface requirements, and design standards |
| `docs/PLAN.md` | Implementation tasks, dependencies, progress, decisions, and blockers |

Each document has a distinct responsibility.

Do not duplicate entire sections between documents.

When information belongs to another document, reference its relevant section instead of copying the information.

---

## 5. Instruction Hierarchy and Conflict Resolution

Follow instructions in the following order, subject to applicable platform and tool-level instructions:

1. Explicit instructions provided by the project owner.
2. Original problem statement and mandatory evaluation contracts.
3. Approved business requirements.
4. Approved architecture and engineering decisions.
5. Repository-level agent operating instructions.
6. Task-specific implementation instructions.
7. Existing implementation conventions.

Existing code is not automatically correct merely because it already exists.

If existing code conflicts with an approved requirement, investigate the discrepancy before modifying it.

If two authoritative documents conflict:

1. Identify the exact conflicting statements.
2. Determine which document owns the disputed information.
3. Determine whether an approved decision already resolves the conflict.
4. Continue independent work where possible.
5. Request clarification if the conflict affects correctness, security, architecture, or evaluation compatibility.

Do not silently choose between materially conflicting business rules.

Do not modify documentation merely to make incorrect implementation behavior appear compliant.

An explicit owner instruction that changes a mandatory evaluation contract must be flagged with its likely consequences before implementation.

---

## 6. Context Management and Selective Reading

### 6.1 General Rule

The agent must consume only the context necessary to complete the current task correctly.

Do not read the entire repository or every documentation file for every implementation task.

However, context optimization must never come at the expense of correctness, security, or requirement compliance.

### 6.2 Beginning a New Session

At the beginning of a new coding session:

1. Read this document if it has not already been loaded.
2. Inspect the current Git branch and working-tree status.
3. Read the current progress summary in `docs/PLAN.md`.
4. Identify the requested task and its dependencies.
5. Locate the authoritative documentation sections relevant to the task.
6. Inspect existing implementation and tests associated with the task.
7. Determine whether implementation can proceed without clarification.

Do not restart the entire project analysis when sufficient context is already available.

### 6.3 Continuing an Existing Session

When continuing within an existing session:

- Reuse previously acquired context.
- Read only newly relevant or changed documentation.
- Inspect files affected by the current task.
- Avoid repeatedly loading unchanged files.
- Check Git diffs when determining what has changed.
- Re-read authoritative sections when previous context is incomplete, stale, or uncertain.

### 6.4 Task-Specific Reading Matrix

| Task category | Required additional references |
|---|---|
| Project initialization | ARCHITECTURE, ENGINEERING |
| Authentication and authorization | REQUIREMENTS, API_CONTRACT, ENGINEERING, TESTING |
| Order management | REQUIREMENTS, ARCHITECTURE, API_CONTRACT, TESTING |
| Database migrations | ARCHITECTURE, ENGINEERING, TESTING |
| Rider management | REQUIREMENTS, ARCHITECTURE, API_CONTRACT, TESTING |
| Location processing | REQUIREMENTS, ARCHITECTURE, API_CONTRACT, TESTING |
| Dispatch processing | REQUIREMENTS, ARCHITECTURE, API_CONTRACT, TESTING |
| Offer acceptance | REQUIREMENTS, ARCHITECTURE, API_CONTRACT, TESTING |
| Payment processing | REQUIREMENTS, ARCHITECTURE, API_CONTRACT, ENGINEERING, TESTING |
| Real-time tracking | REQUIREMENTS, ARCHITECTURE, API_CONTRACT, TESTING |
| ETA calculation | REQUIREMENTS, ARCHITECTURE, TESTING |
| AI support | REQUIREMENTS, ARCHITECTURE, API_CONTRACT, ENGINEERING, TESTING |
| Frontend implementation | FRONTEND, API_CONTRACT, TESTING |
| Performance optimization | ARCHITECTURE, ENGINEERING, TESTING |
| Bug fixing | Relevant requirement, implementation, and tests |
| CI/CD and deployment | ENGINEERING, README, relevant PLAN sections |

Read relevant sections rather than complete documents when the required information can be located reliably.

### 6.5 Files to Avoid Reading Unnecessarily

Do not recursively inspect:

- `node_modules/`
- `target/`
- `dist/`
- `build/`
- `.git/` internals
- Generated coverage reports
- Generated API documentation
- Large application logs
- Binary artifacts
- Dependency caches
- IDE-generated files

Inspect generated files only when investigating a specific issue that requires them.

Use targeted repository searches, file listings, Git diffs, and relevant symbol searches before opening large numbers of files.

---

## 7. Mandatory Pre-Implementation Workflow

Before writing or modifying implementation code, the agent must establish:

- Which requirement or task is being implemented.
- Which acceptance criteria must be satisfied.
- Which modules are affected.
- Which existing implementation can be reused.
- Which tests already exist.
- Which additional tests are required.
- Which database or infrastructure changes are necessary.
- Which API contracts must remain unchanged.
- Which security and concurrency risks apply.
- Whether any dependency is missing or incomplete.

The agent must inspect the existing implementation before introducing new abstractions, services, utilities, components, or configuration classes.

If the requested task is already implemented:

1. Verify its behavior against the requirement.
2. Inspect its tests.
3. Run the relevant verification.
4. Report whether additional work is necessary.

Do not reimplement working functionality simply because a new task description resembles an existing implementation.

---

## 8. Scope Control

### 8.1 Task Boundaries

Implement only the approved task and changes reasonably necessary for its completion.

Do not expand the scope independently.

The agent must not:

- Redesign unrelated modules.
- Replace functioning libraries without justification.
- Rewrite entire files for minor changes.
- Introduce unrelated UI improvements.
- Rename packages or public interfaces unnecessarily.
- Perform repository-wide formatting changes.
- Add speculative features.
- Implement future requirements prematurely.
- Modify working business rules without authorization.

### 8.2 Necessary Supporting Changes

Supporting changes are permitted when they are required to satisfy the current task.

Examples include:

- Adding a required database migration.
- Extending a shared validation component.
- Updating a DTO required by an approved API contract.
- Correcting an existing defect that directly blocks the current requirement.
- Adding infrastructure configuration required for integration tests.

Supporting changes must remain proportional to the task.

### 8.3 Unrelated Defects

If an unrelated defect is discovered:

- Record it in the appropriate section of `docs/PLAN.md`.
- Explain its impact briefly.
- Continue the current task if the defect does not block it.
- Do not silently expand the implementation scope.

Critical security or data-integrity defects must be reported immediately.

---

## 9. Engineering Principles

All implementation must follow practical software engineering principles.

These principles must guide the design rather than become a justification for unnecessary abstraction.

### 9.1 Single Responsibility Principle

Each class, component, and module should have one coherent responsibility.

Examples:

- Controllers handle HTTP concerns.
- Services coordinate business operations.
- Repositories handle persistence.
- Workers process asynchronous jobs.
- Security components handle authentication and authorization.
- Mappers convert between representations.
- AI tools expose narrowly scoped application capabilities.

Avoid classes that combine unrelated responsibilities.

Do not split simple cohesive behavior into multiple classes merely to satisfy an arbitrary class-size target.

### 9.2 Open/Closed Principle

Design components for extension where meaningful variation is expected.

Potential extension points include:

- Rider assignment strategies.
- ETA calculation strategies.
- AI model integrations.
- Event publication mechanisms.

Do not introduce strategy interfaces or plugin systems unless they solve a real requirement or improve meaningful testability.

### 9.3 Liskov Substitution Principle

Alternative implementations of an abstraction must preserve its behavioral contract.

Implementations must not introduce unexpected restrictions, side effects, or inconsistent error semantics.

### 9.4 Interface Segregation Principle

Interfaces should expose only the operations required by their consumers.

Avoid large interfaces that combine unrelated capabilities.

Do not create an interface for every class when no meaningful abstraction boundary exists.

### 9.5 Dependency Inversion Principle

Business logic should depend on appropriate abstractions at architectural boundaries.

External infrastructure, time sources, event publishers, and AI providers should be replaceable or controllable where necessary for testing and reliability.

Use constructor injection for mandatory dependencies.

Avoid field injection and service-locator patterns.

### 9.6 DRY — Don't Repeat Yourself

Business rules must have a single authoritative implementation wherever practical.

Do not duplicate:

- Order transition validation.
- Authorization rules.
- Payment verification logic.
- Rider capacity calculations.
- Offer expiration checks.
- Error response construction.
- Reusable frontend API logic.

Before extracting shared code, confirm that the duplicated behavior represents the same responsibility.

Similar-looking code does not always represent the same business concept.

### 9.7 KISS — Keep It Simple

Prefer the simplest implementation that satisfies the approved requirements reliably.

Avoid:

- Unnecessary design patterns.
- Excessive inheritance.
- Deep abstraction hierarchies.
- Complex configuration mechanisms.
- Unnecessary distributed infrastructure.
- Generic frameworks built for hypothetical future requirements.

### 9.8 YAGNI — You Aren't Gonna Need It

Implement functionality required by the approved project scope.

Do not build:

- Unrequested microservices.
- Unrequested payment providers.
- Unrequested authentication providers.
- Unrequested administrative features.
- Speculative scaling infrastructure.
- Unnecessary generic utility libraries.

Future extensibility is valuable only when its implementation cost is justified.

### 9.9 Additional Principles

The agent must also apply:

- Separation of concerns.
- Explicit dependency management.
- Composition over inheritance where appropriate.
- Fail-fast validation.
- Defense in depth.
- Least privilege.
- Deterministic behavior where possible.
- High cohesion and low coupling.
- Explicit transaction boundaries.
- Clear ownership of mutable state.
- Backward-compatible contract evolution where applicable.

---

## 10. Architectural Boundary Enforcement

The approved architecture is a feature-based modular monolith.

The agent must preserve module boundaries and avoid uncontrolled cross-module dependencies.

The conceptual dependency flow is:

    HTTP Controller
          |
          v
    Application / Business Service
          |
          v
    Repository / Infrastructure Boundary
          |
          v
    PostgreSQL / Redis / External Systems

Asynchronous processing follows the approved event and worker architecture.

The exact module structure is maintained in `docs/ARCHITECTURE.md`.

### 10.1 Controller Responsibilities

Controllers may:

- Parse HTTP requests.
- Trigger request validation.
- Resolve authenticated identities.
- Invoke application services.
- Return contract-compliant responses.

Controllers must not:

- Contain substantial business logic.
- Directly coordinate rider assignment.
- Implement transaction-heavy workflows.
- Directly manipulate database entities through repositories.
- Perform long-running dispatch processing.
- Duplicate authorization or state transition logic.

### 10.2 Service Responsibilities

Services coordinate business operations and enforce business invariants.

Services should:

- Validate domain-specific conditions.
- Coordinate repositories and infrastructure.
- Define appropriate transaction boundaries.
- Enforce resource ownership.
- Maintain consistent failure behavior.

Services must not become unstructured collections of unrelated methods.

### 10.3 Repository Responsibilities

Repositories are responsible for persistence and approved database access patterns.

Repositories must not:

- Contain HTTP response logic.
- Implement unrelated application workflows.
- Hide unexpected business side effects.

### 10.4 Module Dependencies

Do not create circular dependencies between feature modules.

Cross-module interactions must occur through approved service interfaces, application boundaries, or domain events where appropriate.

Shared packages must contain genuinely reusable infrastructure or common behavior.

Do not use shared packages as dumping grounds for unrelated business logic.

---

## 11. Code Quality Requirements

### 11.1 General Standards

All code must be:

- Readable.
- Explicit.
- Consistent.
- Testable.
- Maintainable.
- Appropriately documented.
- Free from unnecessary complexity.

Use descriptive names that communicate intent.

Prefer clear control flow over unnecessarily compact expressions.

### 11.2 Naming

Names must reflect business meaning.

Prefer:

- `OrderStatus`
- `RiderCapacityService`
- `DispatchWorker`
- `PaymentWebhookVerifier`
- `OfferExpirationPolicy`

Avoid vague names such as:

- `Manager`
- `Helper`
- `ProcessorUtil`
- `DataHandler`
- `CommonService`

Generic names are acceptable only when their responsibility is genuinely generic and clearly scoped.

### 11.3 Methods and Classes

Methods should perform a coherent operation.

Avoid:

- Excessively long methods.
- Deeply nested conditionals.
- Hidden side effects.
- Excessive method parameters.
- Large mutable global objects.
- Unnecessary static state.
- Uncontrolled thread creation.

Do not enforce arbitrary line limits that reduce readability or create unnecessary fragmentation.

### 11.4 Comments and Documentation

Comments should explain:

- Why a non-obvious decision was made.
- Important concurrency guarantees.
- Transaction and locking assumptions.
- Security-sensitive behavior.
- External protocol requirements.
- Complex algorithms or business invariants.

Do not write comments that merely restate obvious code.

Remove or update stale comments when changing the associated implementation.

### 11.5 Temporary Code

Do not leave:

- Unused imports.
- Dead code.
- Commented-out implementations.
- Debug print statements.
- Unresolved placeholders in completed features.
- Fake production responses.
- Hardcoded test identities.
- Temporary credentials.
- Disabled security checks.

A deferred improvement may be recorded in `docs/PLAN.md` when it does not violate current acceptance criteria.

---

## 12. Reuse Before Creation

Before creating any new class, service, repository, utility, component, configuration, or dependency:

1. Search for existing functionality.
2. Inspect whether the existing implementation can satisfy the requirement.
3. Determine whether extending it is architecturally appropriate.
4. Evaluate whether a new implementation is genuinely necessary.

Do not create parallel implementations of the same responsibility.

Examples of prohibited duplication:

- Multiple JWT validation implementations.
- Multiple independent order transition validators.
- Separate rider capacity calculations for different endpoints.
- Duplicate webhook signature verification.
- Multiple inconsistent Redis connection configurations.
- Duplicate frontend API clients.
- Duplicate date and time conversion logic.

When existing code is unsuitable, explain the reason and make the smallest justified structural improvement.

---

## 13. Test-Driven Development

TDD is mandatory for functional implementation.

The development cycle is:

    Requirement Analysis
            |
            v
    Identify Acceptance Criteria
            |
            v
    RED: Write Failing Test
            |
            v
    GREEN: Implement Minimum Correct Behavior
            |
            v
    REFACTOR: Improve Code Safely
            |
            v
    Repeat for Remaining Scenarios
            |
            v
    Requirement-Level Verification
            |
            v
    Commit and Push

### 13.1 RED Phase

Before implementing new behavior:

1. Identify the expected behavior.
2. Write a test that expresses the behavior.
3. Execute the test.
4. Confirm that it fails for the expected reason.

A test failure caused by incorrect test setup, missing infrastructure, or unrelated configuration does not establish a valid RED phase.

If a test passes immediately, determine whether:

- The behavior already exists.
- The test is insufficient.
- The scenario does not actually require new implementation.

Do not artificially break working functionality to manufacture a failing test.

### 13.2 GREEN Phase

Implement the smallest correct solution that satisfies the test and the approved architectural constraints.

The implementation must not:

- Hardcode expected test results.
- Bypass validation.
- Disable security.
- Introduce temporary unsafe behavior.
- Return fabricated data.
- Weaken concurrency guarantees.

Run the relevant tests and confirm they pass.

### 13.3 REFACTOR Phase

After achieving GREEN:

- Improve readability.
- Remove meaningful duplication.
- Clarify responsibilities.
- Improve naming.
- Simplify control flow.
- Improve test maintainability.
- Preserve externally observable behavior.

Run the relevant tests after refactoring.

Refactoring is not permission to expand the task scope.

### 13.4 Multiple TDD Cycles per Requirement

A requirement may contain multiple acceptance criteria and edge cases.

Perform as many RED, GREEN, and REFACTOR cycles as necessary to implement the complete requirement.

Do not commit after each individual TDD cycle.

All cycles belonging to the same coherent requirement or approved task should normally remain in the working tree until requirement-level verification is complete.

### 13.5 Bug Fixing

For a reproducible defect:

1. Write a regression test that reproduces the defect.
2. Confirm the expected failure.
3. Implement the correction.
4. Verify the regression test.
5. Verify related behavior.
6. Complete the applicable quality gates.

Do not fix a defect without a regression test when automated reproduction is reasonably possible.

### 13.6 Non-Behavioral Changes

Documentation, formatting, and certain infrastructure changes may not have a meaningful RED phase.

For such changes:

- Do not fabricate tests.
- Perform appropriate validation.
- Verify affected commands, configuration, or build behavior.
- Include the changes in the appropriate coherent task checkpoint.

---

## 14. Requirement-Level Git Policy

### 14.1 Primary Rule

Git commits represent meaningful, verified engineering checkpoints.

They must not represent every individual file modification or intermediate TDD step.

The agent must not commit or push:

- During the RED phase.
- Immediately after an individual GREEN phase.
- After every small refactoring operation.
- After every new class.
- After every individual test.
- After every documentation adjustment.
- While applicable required tests are failing.
- Before the requirement or approved task is fully verified.

### 14.2 Approved Commit Boundary

A commit may be created when:

1. The current requirement or defined implementation task is complete.
2. All applicable acceptance criteria are satisfied.
3. Required TDD cycles have been completed.
4. Relevant unit tests pass.
5. Relevant integration tests pass.
6. Applicable concurrency and security tests pass.
7. Required static analysis and formatting checks pass.
8. The affected application builds successfully.
9. No known task-related regression remains.
10. Documentation and progress records are updated where necessary.
11. The final Git diff has been reviewed.
12. No credentials or generated artifacts are included.

For large requirements, `docs/PLAN.md` may define independently verifiable implementation tasks.

Each such task must represent a coherent, meaningful deliverable rather than an arbitrary file-level change.

### 14.3 Commit Content

A requirement-level commit should include all relevant changes:

- Implementation code.
- Unit tests.
- Integration tests.
- Database migrations.
- Configuration changes.
- Frontend changes where applicable.
- Relevant documentation updates.
- Progress updates.

Tests must be committed alongside the implementation they verify.

Do not maintain a separate untracked testing codebase.

### 14.4 Commit Message Convention

Use Conventional Commits with concise, meaningful descriptions.

Examples:

    feat(auth): implement role-based authentication
    feat(orders): enforce order lifecycle and idempotency
    feat(dispatch): implement concurrent rider assignment
    feat(payments): verify signed payment webhooks
    feat(tracking): deliver real-time order updates
    feat(support): integrate grounded AI support tools
    fix(dispatch): prevent expired offer acceptance
    test(dispatch): verify concurrent assignment invariants
    chore(ci): configure automated quality checks

Do not create separate test-only commits when those tests naturally belong to the current implementation requirement.

### 14.5 Push Policy

Push only after the verified requirement-level commit has been created.

Before pushing:

- Confirm the intended branch.
- Confirm the intended remote.
- Inspect the final commit.
- Confirm that required local verification succeeded.
- Confirm that no unauthorized files are included.

Use the approved branch workflow defined in `docs/ENGINEERING.md`.

Do not force-push or rewrite published history.

After pushing, inspect CI results when available.

A successful local verification does not imply successful remote CI execution.

If CI fails, investigate and correct the failure before declaring the requirement fully verified.

### 14.6 Prohibited Git Operations

Without explicit authorization, do not execute destructive operations such as:

    git reset --hard
    git clean -fd
    git push --force
    git push --force-with-lease
    git branch -D
    git rebase

Do not discard existing user changes.

Do not automatically stage unrelated modified files.

Avoid `git add .` when the working tree contains unrelated or pre-existing modifications.

Do not create release tags or versioning ceremonies unless explicitly requested.

### 14.7 Git State Inspection

Use appropriate commands before and after implementation:

    git status --short
    git branch --show-current
    git diff
    git diff --stat
    git diff --cached
    git log -5 --oneline
    git remote -v

Use only the commands necessary for the current operation.

---

## 15. Testing and Verification Policy

The authoritative testing strategy is maintained in `docs/TESTING.md`.

The agent must select tests according to the risks and responsibilities of the current requirement.

### 15.1 Test Categories

Use appropriate combinations of:

- Unit tests.
- Repository integration tests.
- Service integration tests.
- API contract tests.
- Authentication and authorization tests.
- Database constraint tests.
- Concurrency tests.
- Asynchronous worker tests.
- Redis integration tests.
- Webhook verification tests.
- Real-time communication tests.
- Frontend component tests.
- End-to-end tests.
- Performance and load tests.

Not every task requires every category.

### 15.2 Targeted Test Execution

During development:

- Execute focused tests for the current TDD cycle.
- Execute related module tests after completing a behavior.
- Execute integration tests when infrastructure or module boundaries are affected.
- Execute the applicable regression suite before committing.

Do not repeatedly execute expensive load tests or the entire end-to-end suite after every small code change.

Full regression and performance suites must run at the milestones specified in `docs/TESTING.md` and `docs/PLAN.md`.

### 15.3 Test Integrity

The agent must not:

- Delete failing tests to make builds pass.
- Disable required tests.
- Weaken assertions without justification.
- Replace meaningful integration tests with mocks merely to avoid infrastructure setup.
- Increase timeouts blindly to hide race conditions.
- Ignore intermittent failures.
- Manipulate coverage exclusions to inflate reported coverage.
- Treat successful compilation as successful functional verification.

A failing test must be investigated.

If a test is incorrect, correct it according to the authoritative requirement and explain the change.

### 15.4 Coverage

Coverage targets are maintained in `docs/TESTING.md`.

Coverage is a quality indicator, not proof of correctness.

Prioritize meaningful assertions, business invariants, failure paths, and concurrency behavior over artificially increasing test counts.

### 15.5 Infrastructure Availability

If PostgreSQL, Redis, Docker, or another required dependency is unavailable:

- Identify the actual blocker.
- Continue independent work where possible.
- Do not claim that blocked integration tests passed.
- Do not silently replace required real-infrastructure verification with mocked verification.
- Do not mark the requirement complete while mandatory verification remains blocked.

---

## 16. Concurrency and Data Integrity

Concurrency correctness is a non-negotiable requirement.

The agent must assume that multiple requests, workers, and external events may execute simultaneously.

### 16.1 General Rules

Do not rely exclusively on:

- In-memory locks.
- Java `synchronized` blocks.
- Frontend button disabling.
- Request ordering.
- Single-instance deployment assumptions.
- Read-before-write checks without appropriate atomic protection.

These mechanisms alone do not guarantee correctness across multiple application instances.

Use the approved database constraints, transaction boundaries, locking mechanisms, and atomic operations defined in `docs/ARCHITECTURE.md`.

### 16.2 Authoritative State

PostgreSQL is the authoritative source for durable business state.

Redis supports approved ephemeral, geospatial, messaging, and performance-related responsibilities.

Do not allow Redis cache values to override authoritative durable business invariants.

The system must remain protected against stale cache data and delayed events.

### 16.3 Critical Operations

Apply explicit concurrency analysis to:

- Order creation.
- Idempotency key processing.
- Rider assignment.
- Offer acceptance.
- Offer expiration.
- Rider capacity updates.
- Order cancellation.
- Payment webhook processing.
- Worker retries.
- Duplicate event processing.

### 16.4 Verification

Concurrency tests must exercise actual overlapping operations.

Sequential tests alone are insufficient to demonstrate race-condition safety.

Use real infrastructure where required by the testing specification.

Verify final persisted state, not merely successful HTTP response counts.

---

## 17. Asynchronous Processing Rules

Dispatch processing must not execute synchronously within the order creation HTTP request.

HTTP request handling may validate and persist the required state and initiate the approved durable event publication workflow.

Actual rider discovery, offer creation, timeout handling, reassignment, and retry processing must execute through the approved asynchronous architecture.

The agent must preserve:

- Durable processing guarantees.
- Idempotent consumers.
- Appropriate retry behavior.
- Bounded retry policies.
- Recovery after worker failure.
- Correct event acknowledgment behavior.
- Safe duplicate delivery handling.
- Observability of failed processing.

Do not assume exactly-once message delivery.

Do not use an untracked background thread as a substitute for the approved durable dispatch queue.

The detailed worker and event processing design is maintained in `docs/ARCHITECTURE.md`.

---

## 18. API Contract Protection

`docs/API_CONTRACT.md` is authoritative for external application interfaces.

The original mandatory evaluation contracts must remain compatible.

The agent must not independently change:

- Required endpoint paths.
- HTTP methods.
- Required request headers.
- Required JSON property names.
- Required response structures.
- Authentication requirements.
- Payment signature format.
- Evaluation hook behavior.
- Real-time tracking protocols.

Additional fields or endpoints may be introduced only when compatible with the approved contract and justified by an actual requirement.

The mandatory evaluation interfaces must be tested directly.

Do not implement an evaluator-specific response that bypasses real application behavior.

Evaluation hooks must exercise the same business services and integrity protections used by normal application workflows.

Evaluation-only capabilities must remain controlled through the approved environment configuration.

---

## 19. Security Requirements

The detailed security configuration is maintained in `docs/ENGINEERING.md`.

Security must be enforced by the backend.

Frontend visibility restrictions are not authorization controls.

### 19.1 Authentication and Authorization

The agent must:

- Validate authentication credentials correctly.
- Enforce role-based access.
- Enforce resource ownership.
- Reject unauthorized access.
- Avoid trusting client-supplied identity or role information.
- Apply authorization consistently across protected operations.

### 19.2 Input Validation

Treat all external input as untrusted.

Validate:

- Request bodies.
- Query parameters.
- Path parameters.
- Headers.
- Coordinates.
- Monetary values.
- Identifiers.
- External event payloads.
- AI tool arguments.

Use explicit validation rules and consistent error responses.

### 19.3 Secrets

Never commit:

- Database credentials.
- JWT signing secrets.
- Redis credentials.
- AI API keys.
- Webhook secrets.
- Deployment tokens.
- Personal access tokens.
- Production environment files.

Use environment variables and approved secret-management mechanisms.

An `.env.example` file may contain documented placeholders or explicitly designated public test configuration.

The evaluator's prescribed webhook secret must be supplied through deployment configuration as specified by the evaluation contract.

Do not hardcode it into production application logic.

### 19.4 Logging

Do not log:

- Passwords.
- Complete authentication tokens.
- Secret keys.
- Sensitive payment information.
- Unnecessary personal information.
- Complete sensitive webhook headers.

Use structured logging and appropriate redaction.

### 19.5 Security Shortcuts

Do not disable security to make development or tests easier.

Do not introduce unrestricted CORS, insecure authentication bypasses, or unrestricted evaluation endpoints as temporary production solutions.

Test-specific configuration must remain isolated from deployed application configuration.

---

## 20. AI Integration Governance

Acciora must provide genuine AI-assisted support rather than simulated intelligence or static responses presented as AI output.

The agent must preserve the approved Spring AI integration architecture.

### 20.1 Grounded Responses

AI responses concerning orders, riders, payments, or delivery delays must use actual application data obtained through approved tools or services.

The AI model must not invent:

- Order statuses.
- Rider locations.
- Delivery times.
- Payment outcomes.
- Delay reasons.
- Customer-specific information.

If required information is unavailable, the response must acknowledge the limitation.

### 20.2 Tool Boundaries

AI tools must:

- Expose narrowly scoped operations.
- Validate their arguments.
- Enforce authenticated identity and resource ownership.
- Return only necessary information.
- Avoid exposing credentials or internal infrastructure details.

The AI model must not receive unrestricted database access.

Do not allow the model to execute arbitrary SQL, shell commands, or unapproved application operations.

### 20.3 Prompt Injection

Treat user messages and external text as untrusted data.

User-provided text must not override:

- Authorization rules.
- System instructions.
- Tool restrictions.
- Data access boundaries.
- Application security policies.

### 20.4 Failure Handling

AI provider failures must be handled gracefully.

The application must not fabricate successful model execution.

Deterministic fallback information may be returned when approved, but it must not be misrepresented as a successful AI-generated response.

### 20.5 Testing

Automated tests should use deterministic model substitutes where appropriate.

Real provider integration must be verified separately.

Do not require live paid AI requests for every ordinary test execution.

---

## 21. Database and Migration Governance

All persistent schema changes must use the approved migration mechanism.

Do not manually modify deployed database schemas outside the approved migration workflow.

### 21.1 Migration Rules

- Use ordered, version-controlled migrations.
- Preserve previously applied migrations.
- Add new migrations for subsequent schema changes.
- Include necessary constraints and indexes.
- Verify migration execution against a clean database.
- Verify upgrades from the relevant existing schema when applicable.
- Avoid destructive changes without explicit authorization.

Do not edit an already shared or applied migration merely to simplify the current implementation.

### 21.2 Data Protection

Do not:

- Drop existing databases without authorization.
- Truncate unrelated tables.
- Delete user data to make tests pass.
- Run destructive test setup against shared or deployed databases.
- Execute migrations against an unidentified environment.

Tests must use isolated infrastructure.

Before modifying a deployed database, verify the intended database target and applicable migration plan.

---

## 22. Dependency Management

Use the approved technology versions defined in `docs/ENGINEERING.md`.

Before introducing a dependency:

1. Determine whether the functionality already exists in the approved stack.
2. Verify compatibility with Java, Spring Boot, and the existing dependency graph.
3. Evaluate maintenance and security implications.
4. Determine whether the dependency materially reduces implementation complexity.
5. Obtain approval when the dependency changes an architectural decision.

Do not:

- Add libraries for trivial utility functions.
- Introduce multiple libraries for the same responsibility.
- Upgrade major framework versions during unrelated tasks.
- Override managed dependency versions without justification.
- Use floating or unpinned dependency versions where reproducibility requires pinning.
- Install global tools unnecessarily.

Use the Maven Wrapper for backend builds.

Use the approved frontend package manager and committed lockfile for reproducible frontend installations.

---

## 23. Frontend Implementation Governance

Frontend implementation must follow `docs/FRONTEND.md`.

The frontend exists to demonstrate complete, usable application workflows.

Backend correctness remains the primary engineering priority.

The agent must:

- Use the approved API contracts.
- Reuse shared components.
- Maintain consistent light and dark themes.
- Handle loading, error, empty, and disconnected states.
- Preserve accessibility.
- Maintain responsive layouts.
- Handle authentication and session state correctly.
- Implement reliable real-time connection lifecycle management.

Do not:

- Replace actual backend responses with fabricated production data.
- Implement business invariants exclusively in the frontend.
- Duplicate backend authorization logic as the only security control.
- Introduce unnecessary animations or UI dependencies.
- Prioritize cosmetic changes over incomplete mandatory requirements.

Mock data is acceptable in isolated tests or explicitly identified development fixtures.

---

## 24. Error Handling and Reliability

All application failures must follow the approved error contract.

The agent must:

- Distinguish validation errors from business conflicts.
- Distinguish authentication from authorization failures.
- Preserve appropriate HTTP status codes.
- Handle infrastructure failures explicitly.
- Avoid exposing stack traces or internal exception details to clients.
- Preserve sufficient diagnostic information in logs.
- Apply bounded retries where appropriate.

Do not catch broad exceptions merely to return a successful response.

Do not silently ignore failures.

Do not retry operations indefinitely.

Do not retry non-idempotent operations without an appropriate safety mechanism.

---

## 25. Performance and Resource Management

The system must satisfy the performance and concurrency targets established in `docs/REQUIREMENTS.md` and `docs/TESTING.md`.

The agent should consider:

- Database query efficiency.
- Appropriate indexing.
- Connection pool usage.
- N+1 query prevention.
- Bounded worker concurrency.
- Efficient geospatial queries.
- Redis memory usage.
- Event publication efficiency.
- SSE connection lifecycle.
- Resource cleanup.
- Backpressure.
- Timeout management.

Avoid premature optimization.

Do not introduce additional infrastructure based solely on hypothetical future scale.

Performance claims must be supported by actual measurements.

Do not claim the system supports the target workload merely because its architecture appears capable of doing so.

---

## 26. Documentation Maintenance

### 26.1 Single Source of Truth

Each document owns its designated information.

When a decision changes:

1. Update the authoritative document.
2. Update affected references only when necessary.
3. Avoid duplicating the revised content elsewhere.

### 26.2 Change Permissions

| Document | Modification policy |
|---|---|
| AGENTS.md | Explicit owner approval |
| REQUIREMENTS.md | Approved business requirement changes only |
| ARCHITECTURE.md | Approved architectural changes only |
| API_CONTRACT.md | Approved contract changes only |
| ENGINEERING.md | Approved engineering standard changes |
| TESTING.md | Add or correct justified test scenarios |
| FRONTEND.md | Approved frontend scope or design changes |
| README.md | Update verified setup and usage information |
| PLAN.md | Update implementation progress and decisions |

### 26.3 Prohibited Documentation Behavior

Do not:

- Rewrite complete documents for small changes.
- Generate redundant status documents.
- Duplicate existing requirements.
- Record every minor implementation detail.
- Create additional Markdown files without justification.
- Change acceptance criteria to match failing implementation.
- Remove constraints merely because they are difficult to implement.

### 26.4 Progress Tracking

`docs/PLAN.md` is the central progress record.

Update it after meaningful task completion.

Do not maintain multiple independent progress trackers.

Record concise information:

- Task identifier.
- Completion status.
- Verification performed.
- Significant decisions.
- Remaining blockers.
- Next actionable task.

Do not append full terminal logs or lengthy session transcripts to the plan.

---

## 27. Task Status Management

Use the task status conventions defined in `docs/PLAN.md`.

The following semantics apply:

| Status | Meaning |
|---|---|
| TODO | Implementation has not started |
| IN_PROGRESS | Implementation or verification is underway |
| BLOCKED | A required dependency or verification cannot proceed |
| VERIFIED | Implementation and required local verification are complete |
| DONE | Required commit, push, and applicable CI verification are complete |

Do not mark a task as DONE when:

- Required tests are failing.
- Mandatory tests were skipped.
- Implementation is incomplete.
- An applicable security issue remains unresolved.
- Required integration verification is unavailable.
- The commit or push has not succeeded.
- Required CI verification remains pending.

If CI is not yet configured for an initialization task, record that condition explicitly rather than inventing a CI result.

---

## 28. Autonomous Execution and Approval Boundaries

The agent should proceed independently when requirements and implementation decisions are sufficiently clear.

Do not repeatedly request confirmation for ordinary implementation steps.

The agent may independently:

- Inspect relevant files.
- Write approved implementation code.
- Add required tests.
- Run local builds.
- Execute isolated integration tests.
- Refactor within the approved task scope.
- Update task progress.
- Commit and push verified tasks to the approved branch and remote.

Explicit approval is required before:

- Changing mandatory business requirements.
- Changing evaluator-facing contracts.
- Replacing approved frameworks.
- Introducing major architectural changes.
- Adding unapproved external services.
- Executing destructive database operations.
- Deleting unrelated user files.
- Rewriting Git history.
- Changing deployment targets.
- Performing unapproved production operations.
- Introducing paid infrastructure or services.

When a blocker affects only part of the task, continue safe independent work where practical.

Do not stop the entire workflow unnecessarily.

---

## 29. Environment and Tool Usage

The primary development environment is Windows with WSL2-backed Docker.

The verified environment baseline includes:

- Java 25 LTS.
- Node.js 24 LTS.
- npm 11.
- Git.
- Docker Desktop.
- Docker Compose.

Use the exact approved project tooling and versions maintained in `docs/ENGINEERING.md`.

The agent must:

- Prefer repository-provided scripts and wrappers.
- Use commands compatible with the active shell.
- Verify required infrastructure before integration testing.
- Avoid unnecessary global installations.
- Avoid repeatedly downloading existing dependencies.
- Avoid deleting caches or Docker resources without justification.
- Preserve unrelated local projects and containers.

Do not execute broad cleanup commands such as Docker system pruning without explicit authorization.

Docker availability must be verified before claiming that container-backed tests can run.

---

## 30. Build and CI/CD Governance

The project uses a lightweight CI/CD workflow.

Do not introduce complex release-management infrastructure unless required.

The agent must preserve:

- Reproducible backend builds.
- Reproducible frontend installations.
- Automated static analysis.
- Automated test execution.
- Applicable coverage checks.
- Required integration infrastructure.
- Environment-based configuration.

Do not bypass CI checks to merge or deploy incomplete work.

Do not claim deployment success without verifying the deployed application.

Where applicable, verify:

- Application health.
- Database connectivity.
- Redis connectivity.
- Required API endpoints.
- Evaluation configuration.
- Real-time communication.
- Payment webhook configuration.
- AI provider connectivity.

Detailed CI/CD and deployment procedures are maintained in `docs/ENGINEERING.md`.

---

## 31. Definition of Ready

A task is ready for implementation when:

- Its objective is clear.
- Its requirement identifier is known.
- Its acceptance criteria are defined.
- Required architectural decisions exist.
- Relevant API contracts are available.
- Necessary dependencies are identified.
- Its verification approach is understood.
- No unresolved material ambiguity prevents implementation.

Minor implementation decisions may be resolved independently when they do not alter approved requirements or architecture.

Record significant decisions in `docs/PLAN.md`.

---

## 32. Definition of Done

A requirement or approved implementation task is complete only when all applicable conditions are satisfied.

### Functional Correctness

- [ ] Approved acceptance criteria are satisfied.
- [ ] Required API contracts remain compatible.
- [ ] Relevant business invariants are enforced.
- [ ] Failure scenarios are handled correctly.

### Engineering Quality

- [ ] Code follows approved architectural boundaries.
- [ ] Code follows applicable SOLID, DRY, KISS, and YAGNI principles.
- [ ] No unnecessary abstractions or duplicated logic exist.
- [ ] No unrelated files were modified.
- [ ] No temporary implementation remains in completed functionality.

### Security and Data Integrity

- [ ] Authentication and authorization are correct.
- [ ] Input validation is implemented.
- [ ] Resource ownership is enforced.
- [ ] Applicable concurrency guarantees are verified.
- [ ] No secrets or sensitive data are exposed.

### Testing

- [ ] Required TDD cycles are complete.
- [ ] Relevant unit tests pass.
- [ ] Relevant integration tests pass.
- [ ] Required edge-case tests pass.
- [ ] Applicable concurrency tests pass.
- [ ] Applicable regression tests pass.
- [ ] Required coverage and quality gates pass.

### Documentation

- [ ] Relevant documentation remains accurate.
- [ ] Significant decisions are recorded.
- [ ] PLAN.md reflects the current implementation state.
- [ ] No unnecessary documentation duplication was introduced.

### Version Control

- [ ] Final Git diff has been reviewed.
- [ ] Only intended files are staged.
- [ ] A meaningful requirement-level commit is created.
- [ ] The commit is pushed to the approved remote and branch.
- [ ] Applicable CI verification succeeds.

Any non-applicable condition should be identified rather than falsely reported as completed.

---

## 33. Mandatory Agent Completion Report

After completing a requirement or approved task, provide a concise but verifiable report.

Use the following structure:

### Task Completion Report

**Task:**  
Task identifier and title.

**Status:**  
VERIFIED, DONE, BLOCKED, or IN_PROGRESS.

**Implementation:**  
Brief description of completed functionality.

**Files and Modules:**  
Important files or modules created or modified.

**TDD Verification:**  
Summary of RED, GREEN, and REFACTOR evidence.

**Test Results:**  
Actual executed tests, pass/fail results, and relevant coverage.

**Security and Concurrency:**  
Relevant guarantees verified.

**Quality Checks:**  
Build, linting, formatting, and static analysis results.

**Git:**  
Commit SHA, commit message, branch, push status, and CI status.

**Blockers and Limitations:**  
Any incomplete verification, known defects, assumptions, or unavailable infrastructure.

**Next Task:**  
The next actionable task from PLAN.md.

Do not fabricate test counts, coverage percentages, commit identifiers, deployment URLs, or CI results.

Report only observed results.

Do not include unnecessary implementation narratives or complete terminal logs.

---

## 34. Prohibited Agent Behaviors

The following behaviors are explicitly prohibited:

1. Implementing requirements without understanding their acceptance criteria.
2. Repeatedly reading unrelated documentation.
3. Reimplementing existing working functionality.
4. Duplicating business logic across modules.
5. Introducing unnecessary abstractions.
6. Changing mandatory API contracts without authorization.
7. Weakening tests to obtain successful builds.
8. Skipping mandatory concurrency verification.
9. Bypassing authentication or authorization.
10. Hardcoding credentials.
11. Performing dispatch inside HTTP request processing.
12. Introducing unsafe database concurrency behavior.
13. Fabricating AI responses or application data.
14. Committing incomplete TDD work.
15. Pushing unverified requirements.
16. Creating excessive file-level commits.
17. Rewriting unrelated modules.
18. Silently changing approved architecture.
19. Modifying requirements to justify implementation defects.
20. Reporting unexecuted tests as successful.
21. Claiming unsupported performance results.
22. Creating unnecessary documentation files.
23. Deleting or overwriting unrelated user work.
24. Executing destructive infrastructure operations without approval.
25. Declaring the project complete while mandatory requirements remain unverified.

---

## 35. Standard Execution Sequence

For each approved requirement or implementation task:

    1. Identify the task.
    2. Inspect current Git state.
    3. Read relevant documentation sections.
    4. Inspect existing implementation and tests.
    5. Identify acceptance criteria and risks.
    6. Design the smallest compliant implementation.
    7. Execute RED, GREEN, and REFACTOR cycles.
    8. Complete remaining acceptance criteria.
    9. Run applicable requirement-level verification.
    10. Resolve failures and regressions.
    11. Review security and concurrency behavior.
    12. Review final code and Git diff.
    13. Update relevant documentation and PLAN.md.
    14. Create one meaningful verified checkpoint commit.
    15. Push to the approved remote and branch.
    16. Verify applicable CI results.
    17. Update completion status accurately.
    18. Report results and proceed to the next authorized task.

A remote CI result may become available after the initial commit and push.

Record that result in the next appropriate progress update without creating unnecessary commits solely to change a status label.

Repeat this sequence until the authorized implementation scope is complete.

---

## 36. Final Operating Directive

Acciora must be developed as a coherent, reliable, maintainable application rather than a collection of disconnected features.

Correctness takes precedence over speed.

Verified behavior takes precedence over assumptions.

Business invariants take precedence over convenience.

Explicit requirements take precedence over speculative improvements.

Meaningful engineering checkpoints take precedence over excessive commits.

The agent must implement the approved requirements with disciplined TDD, preserve architectural boundaries, minimize unnecessary work, and maintain accurate verification records throughout development.

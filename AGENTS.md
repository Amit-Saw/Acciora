# Acciora agent instructions

These rules apply to coding agents working in this repository. The project owner's explicit instructions and mandatory evaluator contracts take precedence. Business rules belong in [`docs/REQUIREMENTS.md`](docs/REQUIREMENTS.md); external interfaces belong in [`docs/API_CONTRACT.md`](docs/API_CONTRACT.md). Do not change either to make an implementation appear compliant.

## Project at a glance

Acciora is a Java 25/Spring Boot modular monolith with a React/TypeScript frontend, PostgreSQL durable state, Redis location and messaging support, SSE tracking, and Spring AI tools. The implementation and deployment status can change; use [`docs/PLAN.md`](docs/PLAN.md) and dated evidence rather than assuming a previous deployment note is current.

## Before implementation

1. Check `git status --short`, the current branch, and relevant diffs. Preserve pre-existing and untracked work.
2. Read the current status and dependencies in `docs/PLAN.md`.
3. Read the relevant requirement, architecture, API, engineering, testing, or frontend sections.
4. Search for existing implementation and tests before adding abstractions or dependencies.
5. Identify acceptance criteria, contract constraints, security and concurrency risks, and the verification needed.
6. If authoritative documents materially disagree, identify the conflict and ask for clarification when it affects correctness or contract compatibility.

Keep work within the approved scope. Do not redesign unrelated modules, add speculative features, alter public contracts, or change business rules without approval. Record unrelated defects in `docs/PLAN.md`; report critical security or data-integrity defects promptly.

## Implementation and verification

Use requirement-level TDD for functional changes: write a meaningful failing test, confirm the expected RED, implement the smallest correct behavior, then refactor and rerun relevant tests. Do not manufacture a failure, weaken assertions, or replace real-infrastructure tests with mocks when database or Redis semantics are the subject.

Preserve the feature-based modular monolith and constructor injection. Controllers handle HTTP concerns; services coordinate business operations; repositories own persistence. Keep transactions explicit and short. PostgreSQL is authoritative for durable orders, payments, assignments, and capacity. Redis is not a substitute for those invariants.

Assume requests and workers overlap. Protect order creation, payment events, rider capacity, assignment, cancellation, expiration and retries with the approved database transactions, locking and constraints. Dispatch discovery and offer work must stay asynchronous and outside request processing. Handle duplicate delivery idempotently; do not claim exactly-once messaging.

Enforce authorization and ownership in the backend. Validate untrusted input, redact secrets and personal data from logs, and never commit credentials. AI tools must be narrow, authorized, and grounded in real application data; do not fabricate model success or business facts.

## Testing and operational safety

Use the Maven Wrapper for backend builds and the committed npm lockfile for frontend work. Run the relevant unit, integration, contract, security and concurrency checks for the change. Docker-backed tests require working Docker. Report blocked tests as blocked, not passed.

Load tests are not routine tests. Use only an explicitly authorized target, verify routing and environment first, preserve existing data, and record workload results separately from functional verification. Do not reset databases or Redis, restart or redeploy services, change routing/ownership, or incur paid infrastructure without explicit authorization. Never infer provider-side cause from a 502 or a point-in-time CPU reading.

## Documentation

Keep each document within its purpose. Use relative links and update [`docs/PLAN.md`](docs/PLAN.md) after meaningful verified work. Distinguish implemented, locally verified, deployed verified, historical, planned and blocked behavior. Preserve failed test and workload evidence; do not convert old results into current acceptance claims.

## Git

Before staging, review `git diff` and `git status`. Stage only files belonging to the approved task. Do not discard user changes or use destructive commands such as `git reset --hard`, `git clean -fd`, force-push, or history rewriting without explicit approval.

A commit is appropriate only after the coherent task is complete, relevant tests/builds pass, the final diff is reviewed, documentation is accurate, and no secrets or unrelated files are included. Use a concise Conventional Commit message. Push only the intended verified commit to the approved branch and report observed CI status; never invent a result.

## Completion report

Report the task, status, files changed, verification actually run, any security/concurrency guarantees relevant to the task, commit/push/CI state, and remaining blockers. Use `VERIFIED`, `DONE`, `IN_PROGRESS`, or `BLOCKED` accurately. Do not call a task done while required verification, push, or applicable CI is outstanding.

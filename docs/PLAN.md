# Project status

## Implemented

Acciora implements role-based access, idempotent orders and signed payments, asynchronous dispatch, capacity-safe assignments, rider location and offers, authenticated SSE tracking, approximate ETA, and AI support with authorized tools. The [README](../README.md) explains the workflow; the [requirements](REQUIREMENTS.md) and [API contract](API_CONTRACT.md) define the intended behavior.

The order list now supports optional `sort=created_at,asc` or `sort=created_at,desc`, with descending as the default. Local PostgreSQL-backed integration tests verify ordering, rejected values and generated OpenAPI; this code change has not yet been verified on the deployed backend.

## Verification snapshot — 2026-12-27

- CI passed for `main` commit `41c2f60`; Vercel listed that revision as a ready production deployment.
- A deployed single-order Altare flow reached DELIVERED/PAID, including payment, dispatch, SSE/ETA and a genuine AI tool call. Later, the registration page loaded and Altare readiness returned HTTP 200.
- A later actor-provisioning request returned 403; authenticated API and SSE smoke checks were not repeated.
- The final 100-order workload failed: 71/100 delivered, 12,515 HTTP 502 responses and 156 missed heartbeat deadlines. No 200- or 300-order acceptance followed it. [Benchmark evidence](BENCHMARK.md) retains this result and the separate earlier workloads; deployed capacity is not established.
- Render is intended as a manual standby. Its dashboard showed `DISPATCH_ENABLED=false`, but its readiness request timed out and runtime worker inactivity remains unverified.
- Altare recovered after the workload interruption. The provider-side stop cause and sustained stability remain unverified. Preserve unfinished order data.

These observations are dated, not a guarantee of current service health. Do not infer production acceptance from a passing local test or a historical smoke run.

## Future work

- Verify standby worker inactivity and recovery behavior before any owner-approved rollback.
- Investigate the sandbox stop with provider-side evidence; run further capacity tests only on an explicitly approved, isolated target.
- Consider traffic-aware ETA, checkout/refunds, scaling and automated failover as separate enhancements.

Changes to routing, dispatch ownership, production data or infrastructure require explicit authorization. Keep operational instructions in the [Altare guide](../deployment/altare/README.md), and preserve historical test and workload results in [benchmark evidence](BENCHMARK.md).

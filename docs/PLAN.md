# Project status and implementation record

This file is the concise status index. Detailed requirements and designs remain in their owning documents; workload data and incident evidence remain in [BENCHMARK.md](BENCHMARK.md), [ROOT_CAUSE_ANALYSIS.md](ROOT_CAUSE_ANALYSIS.md), and the retained files under `benchmarks/`.

## Current status (2026-12-27)

**Final deployed acceptance: BLOCKED / NOT ACCEPTED.** The Vercel production bundle targets Altare. Altare is the primary backend and Render is intended as the manual standby; no automatic failover is configured. Render was reported with `DISPATCH_ENABLED=false`, but the backend source does not bind that variable and its scheduled outbox/dispatch workers are unconditional. Effective Render worker state and single-worker ownership are therefore **unverified**.

A fresh one-order flow on Altare completed DELIVERED/PAID, with idempotency replay, signed payment, offer acceptance before expiry, capacity release, SSE/ETA, and a genuine Groq tool call. The single authorized 100-order Altare campaign then failed: 100 orders were created, paid, accepted and marked ready; 72 were assigned and picked up; 71 were delivered; 28 remained READY/PAID awaiting assignment; one remained PICKED_UP/PAID. The simulator recorded 12,515 HTTP 502 failures, 156 heartbeat deadline misses, and zero assignment/capacity/counter integrity violations. Runtime duration was 829.5 seconds. No official 200- or 300-order workload followed.

Altare became unavailable during/after the run. The sandbox was manually started and the existing bounded recovery launcher was invoked; readiness later returned HTTP 200 with one Java and one Redis process. The release remained `6be1d7247caf3ee13d086f615fa904913b232ec5`, the production database remained `acciora_submission`, and Redis namespace remained `acciora:altare-prod`. The provider-side power-event cause is unknown. This is a recovery observation, not proof of stable operation or permanent resolution. No retry, data reset, or production routing change was made.

The post-run read-only database summary was 89 DELIVERED/PAID, 1 PICKED_UP/PAID, 30 READY/PAID, and 100 earlier PLACED/PENDING orders. It found no duplicate active assignments, capacity violations, rider-counter mismatches, or pending offers. The delivered/ready totals include earlier records; the workload report is the source for campaign counts. Preserve all unfinished orders.

## Milestone index

| Area | Status | Evidence / authority |
|---|---|---|
| Backend functional requirements and mandatory contracts | Implemented; local test evidence recorded historically | [Requirements](REQUIREMENTS.md), [API contract](API_CONTRACT.md), historical checkpoints below |
| Frontend workflows and tracking | Implemented; live one-order tracking path verified on Altare; full browser acceptance is not implied | [Frontend](FRONTEND.md) |
| Local integration/concurrency suite | Prior successful runs recorded; rerun for current source before claiming current CI health | [Testing](TESTING.md) |
| Deployed single-order end-to-end flow | Verified on Altare on 2026-12-27 | [Benchmark](BENCHMARK.md) |
| 100-order internal campaign | Failed on Altare on 2026-12-27 | [Benchmark](BENCHMARK.md); no raw report is retained in this repository |
| Official 200/300 workload | Earlier 200-order run failed on 2026-12-26; no 200/300 run followed the final 100-order failure | [Benchmark](BENCHMARK.md) and [root-cause analysis](ROOT_CAUSE_ANALYSIS.md) |
| Altare stability / stop cause | Recovery observed; cause and sustained stability unverified | [Root-cause analysis](ROOT_CAUSE_ANALYSIS.md) |
| Automatic failover | Not implemented; rollback is manual | [Altare deployment guide](../deployment/altare/README.md) |

## Significant milestones

Earlier implementation checkpoints established the main contracts and implementation: role-based authentication and ownership, idempotent order creation, signed/idempotent payment webhooks, asynchronous outbox/Redis Streams dispatch, atomic offer acceptance, database-backed capacity enforcement and release, authenticated SSE snapshots, approximate stage-aware ETA, deterministic delay classification, authorized AI tools, and evaluator actor provisioning. The test and commit evidence for those checkpoints is retained in Git history. This summary does not substitute for a fresh build or current deployment verification.

The following later milestones materially affect current operational status:

- `bd406c` was deployed to Render against the dedicated submission database; a four-order smoke and a separate one-order workflow passed. Subsequent changes and cutover state are superseded by the later Altare deployment record.
- `bd833b0` added a frontend API-base SSE correction; `835bc0c` added the bounded Altare recovery launcher. Their CI results were recorded as passing. This does not establish that the sandbox cannot stop or that the provider restarts a stopped sandbox.
- On 2026-12-27 the frontend bundle and Altare deployment were verified to route production requests to Altare. Render was reported with `DISPATCH_ENABLED=false`, but source does not consume that variable; effective standby worker state remains unverified. Release `6be1d72` was confirmed on Altare.
- The Altare single-order E2E passed; the final 100-order workload failed as summarized above. A separate 200-order workload had already failed on 2026-12-26; no further 200/300 workload was run after the final 100-order failure.

## Working rules for status updates

- Use `TODO`, `IN_PROGRESS`, `BLOCKED`, `VERIFIED`, and `DONE` according to the definitions in [AGENTS.md](../AGENTS.md). `DONE` additionally requires the approved commit, push, and applicable CI.
- State which environment and revision a result describes. Separate unit/integration evidence, browser smoke evidence, workload results, and current health checks.
- Preserve failures, incomplete work, and unverified causes. Do not convert a historical simulator PASS into current deployment acceptance.
- Do not record secrets, tokens, customer credentials, or raw sensitive logs. Keep generated workload reports under their approved evidence path.
- Update this index only when meaningful verified status changes; do not append session transcripts.

## Next safe action

Before further production operation, confirm effective worker ownership and the unsupported `DISPATCH_ENABLED` setting with the owner/provider; the source currently provides no worker-disable condition. Also obtain the provider-side reason for the Altare sandbox power event and confirm recovery/startup behavior. Keep routing and dispatch ownership unchanged until both issues are resolved. Do not run another campaign or alter unfinished production data without explicit authorization and a verified preflight.

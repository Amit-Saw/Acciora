# ACC-045 — Final Performance Benchmark

**Status as of 2026-12-26: BLOCKED — no runs from the requested 25-run campaign are accepted.**

## Executive summary

This report records what is known without turning historical simulator passes into a new benchmark result. The corrected dispatch reservation logic is verified locally, including an actual overlapping PostgreSQL/Redis test. The final Altare workload matrix has not been run against that corrected version. No new capacity, success-rate, latency, throughput, or NFR claim is made.

The campaign is blocked because the public Altare candidate has evaluation actor creation disabled, the shared isolated branch already contains prior run data and backlog, and no supported non-destructive per-run isolation/cleanup mechanism has been verified. A clean run cannot be established merely by provisioning new actors: old actors and dispatch work can remain eligible. Resetting or deleting data is prohibited. The candidate also has a history of unexplained platform-level stops. Those conditions would make repeated runs statistically and operationally incomparable.

## Infrastructure and application version

| Component | Verified configuration | Benchmark status |
|---|---|---|
| Altare sandbox | Existing native Ubuntu sandbox; 1.25 CPU allocation and 2 GiB cgroup memory limit observed | Retained; no resize or migration |
| PostgreSQL | Existing isolated Neon child branch used by the candidate | Connectivity and branch cleanliness not reverified for this campaign |
| Redis | Existing co-located Redis and isolated namespace | No flush or reset performed |
| Vercel | Existing public frontend still serves a bundle targeting Render | No routing change or production redeploy |
| Candidate API | `https://acciora-api.go.altare.global` | Previously UP; health must be rechecked before any future run |
| Candidate artifact | Previously recorded JAR SHA-256 `66221802dcd01fd8b235486f315f5ef7029236ddab60baceb9f3abf634ac921e` | **Pre-fix build; not this source version** |
| Corrected local artifact | `backend/target/backend-0.0.1-SNAPSHOT.jar`, SHA-256 `34163236DDFC1BECF07E79CC6131273DB986CC9FBC72C4E172D8CAA71C830774` | Built by the local `./mvnw verify`; not deployed |
| Corrected source | Current branch contains the nearest-first capacity reservation fix | Not deployed; build output is a local verification artifact, not a published candidate |
| Hosting cost | No purchase or plan upgrade made | Invoice/actual marginal cost: **NOT MEASURED** |

Evaluation mode was previously turned off on the candidate. Enabling the unauthenticated evaluator actor endpoint on a public host is not part of this report; the endpoint must remain disabled unless it is enabled for a controlled isolated acceptance window and then verified disabled again. No evaluator access was claimed.

## Method and run controls

The planned matrix contains five sequential runs for each of 50, 100, 150, 200, and 300 orders (4,000 orders total). The first run in each group is a cold **application-process** run and the other four are warm. A full sandbox or dependency restart must be separately recorded; a cold application process is not an infrastructure restart.

The official presets remain unchanged:

- 200-order mandatory preset: 100 riders, capacity 2, 10 orders/second, 5-second rider locations.
- 300-order evaluation preset: 100 riders, capacity 2, 2.5 orders/second, 5-second rider locations, 120-second submission window.

The smaller workloads are planned with the same 100 riders, 10 restaurants, 100 customers, capacity 2, and a 120-second submission window (`arrivalRate = orders / 120`). This changes only order count and its rate; it does not reduce rider activity, endpoint polling, heartbeat deadlines, or integrity checks.

No campaign run has a verified baseline, run ID, raw result, or candidate version. Runs are sequential by design and will not be backfilled with retry passes. Historical workload notes are retained only as context, not included in these aggregates.

### 120-second interpretation

`docs/TESTING.md` §17.3 calls 120 seconds the order-submission window. `docs/REQUIREMENTS.md` §22.2 describes approximately two minutes of execution and derives 2.5 orders/second. These passages do not establish that every delivery must finish within 120 seconds. The original evaluator's precise timing interpretation remains unverified. Delivery completion, heartbeat gates, business integrity, workload submission, and NFR objectives must be reported as separate classifications.

## Campaign results

| Orders | Runs passed | Avg. delivered | Success rate | Avg. latency | p50 | p95 | p99 | Avg. RPS | Avg. requests | Avg. completion time |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 50 | NOT MEASURED (0/5 run) | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED |
| 100 | NOT MEASURED (0/5 run) | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED |
| 150 | NOT MEASURED (0/5 run) | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED |
| 200 | NOT MEASURED (0/5 run) | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED |
| 300 | NOT MEASURED (0/5 run) | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED |

There are no pooled request observations for this campaign, so no aggregate percentiles or charts are available. Averages of run-level percentiles will not be represented as pooled percentiles.

## Endpoint and infrastructure evidence

| Evidence | Observed value | Scope and limitation |
|---|---:|---|
| HTTP endpoint-wise latency/counts | NOT MEASURED for this campaign | Existing simulator JSON files predate the requested matrix and lack request-level samples |
| SSE establishment/event latency | NOT MEASURED | Simulator uses HTTP workflows and does not measure SSE separately |
| External requests per order | NOT MEASURED | No campaign request totals; internal database and Redis operations are not external HTTP requests |
| Allocated CPU and memory | 1.25 CPU; 2 GiB cgroup memory limit | Previously read from the existing sandbox |
| HikariCP active connections | 15/15 during a prior cold workload diagnostic | Previous candidate/build, not current code |
| HikariCP pending connections | Peaks of 54–87 in prior diagnostics | Previous candidate/build; not a campaign average |
| Hikari acquisition wait | Reached the configured 30-second timeout in a prior cold run | Previous candidate/build |
| cgroup throttling | 134.8 seconds cumulative in one prior 150-second sample | Historical single observation; not average utilization |
| Heap use | Approximately 1.2 GiB of 2 GiB in a prior diagnostic | Historical sample; no campaign GC/heap time series |
| Redis latency | Prior timers approximately 5–20 ms | Historical observation; command volume, evictions, and memory not measured |
| Shutdowns | Three prior platform-level sandbox stops; cause unconfirmed | No application exit in the captured supervisor evidence; not a controlled restart series |
| Startup/readiness duration | NOT MEASURED for this campaign | No three-cycle controlled series |
| PostgreSQL query counts/latency | NOT MEASURED for this campaign | Hikari queueing observed; no query-level profiler series |

The prior measurements point to HikariCP/PostgreSQL queueing under the cold submission ramp as a measured bottleneck in those runs. CPU throttling and Neon cold autoscaling were also observed. These are historical diagnostics, not a proven bottleneck ranking for the corrected candidate. Exact CPU averages/peaks, memory averages/peaks, GC pauses, PostgreSQL query totals, and Redis eviction/command counts are unavailable and are explicitly **NOT MEASURED**.

## Functional correctness and acceptance

Local verification on 2026-12-26: in a detached worktree at pre-fix `7f5f4dd`, the updated `DispatchAssignmentIT#shouldKeepUsingNearestRiderWhilePendingOffersLeaveCapacity` failed for the expected reason: the old implementation chose the farther rider while the nearest still had capacity. On the corrected tree, the focused dispatch tests passed (11 tests, including the overlapping PostgreSQL/Redis integration test). Full `backend/./mvnw verify` passed with 269 unit tests and 290 integration tests (2 skipped); JaCoCo checks passed. `simulator/npm test` passed all 23 tests. These results validate local source and test infrastructure only; they are not deployed workload measurements.

| Classification | Current status | Evidence |
|---|---|---|
| Dispatch nearest-eligible behavior | PASS locally | Focused nearest-capacity and farther-rider tests pass; a valid recorded RED run against the pre-fix implementation was not established |
| Capacity reservation under overlapping dispatch | PASS locally | Real PostgreSQL/Redis test with three overlapping jobs: two reservations on the nearest capacity-two rider, then one on the farther rider |
| Deployed corrected candidate | NOT MEASURED | Corrected version has not been deployed |
| Delivery completion on corrected candidate | NOT MEASURED | No current-version workload executed |
| Mandatory 200-order acceptance | NOT MEASURED | No five-run campaign |
| 300-order evaluation acceptance | NOT MEASURED | No five-run campaign; evaluator access disabled |
| NFR compliance | NOT MEASURED | No current-version endpoint workload distribution |
| Infrastructure stability | PARTIAL | Candidate was previously healthy when checked, but has unexplained historical platform stops |
| Highest consistently successful workload | NOT MEASURED | No valid repeated campaign results |
| Highest mandatory-compliant workload | NOT MEASURED | No valid 200-order campaign |
| Highest NFR-compliant workload | NOT MEASURED | No current-version NFR campaign |
| Recommended demonstration capacity | NOT ESTABLISHED | Use only a verified smoke workflow until benchmark isolation is available |

Passing local concurrency tests do not substitute for the mandatory deployed workloads. Historical simulator notes recorded deliveries at 200 and 300 orders, but they did not establish five independently clean repetitions on the corrected build and are not used to classify acceptance here.

## Request amplification and unavailable telemetry

The simulator now records one sanitized observation per external HTTP request (operation, response status or network outcome, duration, timestamp) and endpoint summaries split into successful and failed latency. It records no request body, authorization header, token, payment signature, or response payload. A run's external request totals and rates can therefore be computed without presenting database queries, Redis commands, scheduled worker actions, or SSE messages as HTTP requests.

Database query totals, Redis command totals, and event-to-SSE propagation require separate server-side instrumentation or controlled observation and remain **NOT MEASURED**. SSE is not part of the current simulator request sample.

## Raw evidence and charts

- Existing historical simulator reports are in [`simulator/reports/`](../simulator/reports/). They are not the 25-run campaign and must not be pooled with future results.
- The current campaign has no raw run files. `benchmarks/results/README.md` records this explicitly.
- No charts are generated because there is no accepted campaign dataset. See `benchmarks/charts/README.md`.

## Reproduction and next steps

Run from `simulator/` after a corrected candidate is built, deployed, version-verified, healthy, and shown to have isolated clean workload conditions. Provide secrets only through the local environment or secret manager; never place them in shell history, command-line arguments, reports, or committed files.

1. Set `PAYMENT_WEBHOOK_SECRET` locally without printing it.
2. Set `ACCIORA_APP_VERSION` to the deployed commit and artifact identifier.
3. Confirm health, Flyway state, Redis, dispatch backlog, previous actor/workload isolation, resource baseline, and evaluation endpoint access.
4. For 50/100/150 orders, use scenario `evaluation` with `--orders <n>` and `--arrival-rate <n/120>`. Leave all other actor and simulator settings unchanged.
5. Use the exact `mandatory` and `evaluation` presets for 200 and 300 orders.
6. Supply a unique `--benchmark-run-id`, `--startup-state cold|warm`, and `--report ../benchmarks/results/<run-id>.json`. Record full infrastructure restarts separately; `startup_state` only labels application-process state.
7. Execute one cold and four warm runs per size in ascending order. Do not overlap runs or replace a failed run. Verify integrity and backlog before proceeding.
8. Aggregate pooled request observations (not means of percentile values), retain failed-run reliability, and add charts only from these measured results.

Until clean actor/data isolation and authorized evaluator access are established on the existing candidate, do not begin the 25-run matrix. Do not reset Neon, flush Redis, delete old actors, migrate nodes, upgrade plans, or switch production routing to make the matrix appear clean.

## Known limitations and blockers

- No supported per-run delete/reset or clean child-branch workflow has been verified for the shared candidate; existing backlog could contaminate all repetitions.
- The public candidate evaluator actor endpoint is currently disabled. Enabling it exposes an unauthenticated actor-creation route, so the controlled isolation/security boundary must be established before use.
- Corrected dispatch code is local and not deployed or tied to a published artifact.
- GHCR publishing permission remains unresolved and PR #1 has a failed image-publish check.
- Altare shutdown cause and supported automatic sandbox recovery remain unconfirmed.
- Hikari/PostgreSQL cold-run contention was measured historically; no new benchmark comparison exists.
- Production frontend routing still points to Render. No cutover was authorized or performed.

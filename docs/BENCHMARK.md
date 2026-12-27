# ACC-045 - Final Performance Benchmark

**Current acceptance status (2026-12-27): BLOCKED - the final Altare-targeted 100-order run failed.**

## Latest acceptance sequence - 2026-12-27

This later sequence supersedes earlier deployment-routing and candidate-status notes below; it does not erase their separate run evidence. Vercel Production was verified to target Altare, release `6be1d7247caf3ee13d086f615fa904913b232ec5`. Render was reported with `DISPATCH_ENABLED=false` as a manual standby. Current `origin/main` maps this setting to the dispatch-worker condition, but the live standby's effective configuration and inactivity remain unverified. A fresh one-order Altare end-to-end flow reached DELIVERED/PAID, including idempotency replay, signed payment, timely offer acceptance, capacity release, SSE/ETA, and a genuine Groq tool call.

The subsequent single 100-order Altare workload failed: 71/100 delivered, 12,515 HTTP 502 responses, 156 missed heartbeat deadlines, and zero reported assignment/capacity/counter integrity violations. The run lasted 829.5 seconds. Altare became unavailable during/after the run and was manually restored. Readiness later returned HTTP 200 with one Java and one Redis process; release `6be1d7247caf3ee13d086f615fa904913b232ec5`, database `acciora_submission`, and Redis namespace `acciora:altare-prod` were observed. The provider-side power-event cause remains unknown; this recovery observation does not establish sustained stability.

The workload's 100 orders were created, paid, accepted, and marked ready; 72 were assigned/picked up, 71 delivered, 28 remained READY/PAID awaiting assignment, and one remained PICKED_UP/PAID. A separate read-only reconciliation included earlier records and found 89 DELIVERED/PAID, 1 PICKED_UP/PAID, 30 READY/PAID, and 100 earlier PLACED/PENDING orders, with no duplicate active assignments, capacity violations, rider-counter mismatches, or pending offers. Do not confuse these database-wide totals with the workload counts or reset unfinished state.

A distinct 200-order workload had already failed on 2026-12-26 (154 delivered, 1 picked up, 45 ready, 9,961 HTTP 502s, and 105 heartbeat misses); details remain in the [historical incident evidence](../benchmarks/diagnostics/historical-incident-evidence.md). No 200- or 300-order workload was run after the final Dec 27 100-order failure. Earlier 50-order ACC-045 candidate runs below concern a different isolated benchmark setup and are not pooled with these deployment results. No workload is accepted, and no capacity/NFR claim follows.

## Historical isolated ACC-045 campaign details (2026-12-26)

Historical isolated-candidate record: the corrected dispatch candidate was deployed to the existing Altare sandbox; all recorded workload runs used its loopback-only listener. A 10-order smoke delivered all orders with zero integrity violations. Two 50-order workload attempts each delivered all 50 orders with zero integrity violations and no HTTP failures, but missed 30 and 23 strict heartbeat deadlines respectively. A separate scheduled slot failed before actor provisioning because its SSH tunnel was down. No workload-size acceptance or NFR claim is made. The 25-run matrix remains incomplete.

The campaign is blocked by strict heartbeat-deadline misses and repeated Altare sandbox stops. Multiple supervisor/JVM copies were found after the first workload run; after recovery and one additional workload run under a verified single supervisor/JVM, the sandbox stopped again. In a later bounded diagnostic on 2026-12-26, the sandbox was manually started and the existing supervisor was launched once; a separate SSH reconnect found one JVM and readiness HTTP 200. This verifies survival across SSH-session loss only, not sandbox restart recovery or host stability. No campaign workload was sent during this diagnostic, and no data was reset or deleted. See the [historical incident evidence](../benchmarks/diagnostics/historical-incident-evidence.md).

## Infrastructure and application version

The following table and the immediately following deployment narrative describe the isolated candidate as observed on 2026-12-26, not the current production deployment. Later deployment observations appear in the latest acceptance sequence above.

| Component | Verified configuration | Benchmark status |
|---|---|---|
| Altare sandbox | Existing native Ubuntu sandbox; 1.25 CPU allocation and 2 GiB cgroup memory limit observed | Retained; no resize or migration |
| PostgreSQL | Isolated Neon schema-only child `acciora-acc045-bench-20261226`, database `acciora_bench` | Flyway 6; initially empty; no reset or deletion performed |
| Redis | Co-located Redis was configured with namespace `acciora:acc045-bench-3ab5f47` | No deliberate flush; availability after sandbox restart is unverified |
| Vercel | Production still targets Render; `perf/remediation-and-feasibility` Preview targets Altare | Preview-only branch override deployed; Production settings/deployment unchanged |
| Candidate API | `https://acciora-api.go.altare.global` | Was public and ready before the recovery attempt; currently unavailable because the sandbox is stopped |
| Candidate artifact | Previously deployed JAR SHA-256 `34163236ddfc1becf07e79cc6131273db986cc9fbc72c4e172d8caa71c830774` | Artifact presence is unverified after the sandbox restart |
| Corrected source | Commit `3ab5f47` | Was deployed to the isolated candidate; candidate is currently offline |
| Hosting cost | No purchase or plan upgrade made | Invoice/actual marginal cost: **NOT MEASURED** |

At the last workload observation, evaluation mode was enabled only on the loopback-bound candidate; actor provisioning was exercised through a local SSH tunnel. The public hostname timed out after binding; no public evaluation route was used. The later bounded lifecycle diagnostic found that the supervisor did not start automatically with the sandbox; it was launched manually. After the owner selected public-demo mode, the candidate was restarted once with `SERVER_ADDRESS=0.0.0.0` and `EVAL_ENABLED=false`. Public readiness returned 200, protected diagnostics/metrics returned 401, and actor generation returned 404. This is an isolated candidate, not a production deployment or workload acceptance.

The `perf/remediation-and-feasibility` Vercel Preview now has a branch-specific `VITE_API_BASE_URL` pointing to the candidate. Its redeployment (`f31HhipyzTAeLdwXqpjobbQHkuoN`) is Ready; preview registration reached Altare (`OPTIONS 200`, `POST 201`), an invalid login returned `401`, and a separate synthetic customer successfully signed in and loaded restaurant discovery (`GET 200`). One ₹10 synthetic order was created and retrieved (`POST 201`, detail `GET 200`); one valid signed test webhook returned `200 PROCESSED`, and the customer detail view subsequently showed `payment_status=PAID`. The order remains `PLACED`; restaurant acceptance and delivery were not attempted. Two synthetic `.invalid` customer accounts were created; no campaign workload was sent. The Production deployment remains on Render; its bundle was verified to contain `acciora-backend.onrender.com` and not the Altare hostname. No Production variable or deployment was changed.

The supervisor/JVM pair remained up for about 15 minutes after the Preview CORS restart, with local and public readiness at 200 and no workload active. A later restart attempt exposed a boot-filesystem issue: the startup command ran, but `/opt/acciora` was absent and the sandbox stopped. The lock-guarded foreground command is saved in Altare startup settings, but it cannot start the app until runtime files are restored to a path verified to persist across sandbox starts. App and Redis data availability are currently unverified. No Neon reset or campaign workload occurred.

## Method and run controls

The planned matrix contains five sequential runs for each of 50, 100, 150, 200, and 300 orders (4,000 orders total). The first run in each group is a cold **application-process** run and the other four are warm. A full sandbox or dependency restart must be separately recorded; a cold application process is not an infrastructure restart.

The official presets remain unchanged:

- 200-order mandatory preset: 100 riders, capacity 2, 10 orders/second, 5-second rider locations.
- 300-order evaluation preset: 100 riders, capacity 2, 2.5 orders/second, 5-second rider locations, 120-second submission window.

The smaller workloads are planned with the same 100 riders, 10 restaurants, 100 customers, capacity 2, and a 120-second submission window (`arrivalRate = orders / 120`). This changes only order count and its rate; it does not reduce rider activity, endpoint polling, heartbeat deadlines, or integrity checks.

Two campaign workload reports and one pre-workload failure manifest have run IDs and candidate metadata; none is accepted. The smoke report is separate from the campaign. Runs are sequential by design and will not be backfilled with retry passes. Historical workload notes are retained only as context, not included in these aggregates.

### 120-second interpretation

`docs/TESTING.md` §17.3 calls 120 seconds the order-submission window. `docs/REQUIREMENTS.md` §22.2 describes approximately two minutes of execution and derives 2.5 orders/second. These passages do not establish that every delivery must finish within 120 seconds. The original evaluator's precise timing interpretation remains unverified. Delivery completion, heartbeat gates, business integrity, workload submission, and NFR objectives must be reported as separate classifications.

## Campaign results

| Orders | Runs passed | Avg. delivered | Success rate | Avg. latency | p50 | p95 | p99 | Avg. RPS | Avg. requests | Avg. completion time |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 50 | 0/5 accepted (2 workload failures; 1 pre-workload failure) | 50/50 in each of 2 workload attempts | NOT AGGREGATED | NOT AGGREGATED | NOT AGGREGATED | NOT AGGREGATED | NOT AGGREGATED | NOT AGGREGATED | NOT AGGREGATED | NOT AGGREGATED |
| 100 | NOT MEASURED (0/5 run) | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED |
| 150 | NOT MEASURED (0/5 run) | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED |
| 200 | NOT MEASURED (0/5 run) | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED |
| 300 | NOT MEASURED (0/5 run) | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED | NOT MEASURED |

Two failed workload runs have request-level observations; no group aggregate or charts are reported from failed, incomplete repetitions. Averages of run-level percentiles will not be represented as pooled percentiles.

### Bounded heartbeat/server-log correlation

After the campaign was paused, timestamped diagnostic snapshots already present
in the Altare application log were matched to each retained heartbeat-miss
batch. In the first 50-order run, miss batches of 16, 5, and 9 riders aligned
with Hikari states of 7/15, 12/15, and 15/15 active (the last with 4 pending),
and database round trips of 25.68, 127.02, and 141.40 ms. The third run's
23-rider miss batch aligned with Hikari 0/15 active and 29.01-ms database /
5.78-ms Redis round trips. Simulator heartbeat start-delay p95 was 2.950 and
2.797 seconds, with maxima of 4.151 and 4.905 seconds; overlapping heartbeat
batches were recorded 3 and 1 times, respectively. This bounded correlation shows
intermittent pool pressure but not a single explanation for all misses. The
diagnostic samples are coarse snapshots, not per-request traces; server,
network, and simulator queue contributions cannot be fully separated. No
workload was run for this analysis. See
[historical incident evidence](../benchmarks/diagnostics/historical-incident-evidence.md).

## Endpoint and infrastructure evidence

| Evidence | Observed value | Scope and limitation |
|---|---:|---|
| HTTP endpoint-wise latency/counts | Failed 50-order runs recorded 13,398 and 11,195 successful requests; zero failed requests | Raw run JSON files; not accepted campaign aggregates |
| SSE establishment/event latency | NOT MEASURED | Simulator uses HTTP workflows and does not measure SSE separately |
| External requests per order | 267.96 and 223.9 in the two failed 50-order runs | Run-level totals / 50 orders; not an accepted aggregate. Internal database and Redis operations are not external HTTP requests |
| Allocated CPU and memory | 1.25 CPU; 2 GiB cgroup memory limit | Previously read from the existing sandbox |
| HikariCP active connections | Prior run peaked at 15/15; aligned samples in corrected 50-order runs ranged from 0/15 to 15/15 | Coarse snapshots near miss batches; not a per-request trace or pooled campaign statistic |
| HikariCP pending connections | Peaks of 54–87 in prior diagnostics; corrected run 1 had 4 near its final miss batch | Coarse aligned snapshot, not a campaign average |
| Hikari acquisition wait | Reached the configured 30-second timeout in a prior cold run | Previous candidate/build |
| cgroup throttling | 134.8 seconds cumulative in one prior 150-second sample | Historical single observation; not average utilization |
| Heap use | Approximately 1.2 GiB of 2 GiB in a prior diagnostic | Historical sample; no campaign GC/heap time series |
| Redis latency | Prior timers approximately 5–20 ms | Historical observation; command volume, evictions, and memory not measured |
| Shutdowns | Three prior platform-level sandbox stops; cause unconfirmed | No application exit in the captured supervisor evidence; not a controlled restart series |
| Startup/readiness duration | One observed readiness after a cold application start; no controlled series | Multiple supervisor instances and startup retries were later found |
| PostgreSQL query counts/latency | Query-level profiling NOT MEASURED; coarse database round-trip snapshots captured near miss batches | Corrected run samples ranged from 25.68–141.40 ms near run 1 misses and 29.01 ms near run 3 miss; not per-heartbeat attribution |

The prior measurements point to HikariCP/PostgreSQL queueing under the cold submission ramp as a measured bottleneck in those runs. CPU throttling and Neon cold autoscaling were also observed. These are historical diagnostics, not a proven bottleneck ranking for the corrected candidate. Exact CPU averages/peaks, memory averages/peaks, GC pauses, PostgreSQL query totals, and Redis eviction/command counts are unavailable and are explicitly **NOT MEASURED**.

## Functional correctness and acceptance

Local verification on 2026-12-26: in a detached worktree at pre-fix `7f5f4dd`, the updated `DispatchAssignmentIT#shouldKeepUsingNearestRiderWhilePendingOffersLeaveCapacity` failed for the expected reason: the old implementation chose the farther rider while the nearest still had capacity. On the corrected tree, the focused dispatch tests passed (11 tests, including the overlapping PostgreSQL/Redis integration test). Full `backend/./mvnw verify` passed with 269 unit tests and 290 integration tests (2 skipped); JaCoCo checks passed. `simulator/npm test` passed all 23 tests. These results validate local source and test infrastructure only; they are not deployed workload measurements.

| Classification | Current status | Evidence |
|---|---|---|
| Dispatch nearest-eligible behavior | PASS locally | Focused nearest-capacity and farther-rider tests passed; the pre-fix test failure is recorded above |
| Capacity reservation under overlapping dispatch | PASS locally | Real PostgreSQL/Redis test with three overlapping jobs: two reservations on the nearest capacity-two rider, then one on the farther rider |
| Deployed corrected candidate | DEPLOYED | Commit `3ab5f47`, verified JAR checksum above; health was verified locally through the SSH tunnel |
| Delivery completion on corrected candidate | 50/50 in one failed campaign run; 10/10 smoke | Both completed delivery, but the campaign run failed its strict heartbeat-deadline gate |
| Mandatory 200-order acceptance | NOT MEASURED | No five-run campaign |
| 300-order evaluation acceptance | NOT MEASURED | No 300-order campaign; private evaluator access was used only for smoke/50-order run |
| NFR compliance | NOT MEASURED | No current-version endpoint workload distribution |
| Infrastructure stability | BLOCKED | Multiple supervisor/JVM instances were found; the sandbox stopped again after recovery and another workload attempt |
| Highest consistently successful workload | NOT MEASURED | No valid repeated campaign results |
| Highest mandatory-compliant workload | NOT MEASURED | No valid 200-order campaign |
| Highest NFR-compliant workload | NOT MEASURED | No current-version NFR campaign |
| Recommended demonstration capacity | NOT ESTABLISHED | Use only a verified smoke workflow until benchmark isolation is available |

Passing local concurrency tests do not substitute for the mandatory deployed workloads. Historical simulator notes recorded deliveries at 200 and 300 orders, but they did not establish five independently clean repetitions on the corrected build and are not used to classify acceptance here.

## Request amplification and unavailable telemetry

The simulator now records one sanitized observation per external HTTP request (operation, response status or network outcome, duration, timestamp) and endpoint summaries split into successful and failed latency. It records no request body, authorization header, token, payment signature, or response payload. A run's external request totals and rates can therefore be computed without presenting database queries, Redis commands, scheduled worker actions, or SSE messages as HTTP requests.

Database query totals, Redis command totals, and event-to-SSE propagation require separate server-side instrumentation or controlled observation and remain **NOT MEASURED**. SSE is not part of the current simulator request sample.

## Raw evidence and charts

- Older simulator reports under `simulator/reports/` are local-only and ignored by Git; they are not included as reproducible evidence or pooled with these results.
- The smoke and failed 50-order run are retained with manifests under `benchmarks/results/`; the smoke is not part of the 25-run matrix.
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

Do not continue the 25-run matrix while the existing sandbox is stopped or until stable operation is established. Do not reset Neon, flush Redis, delete old actors, migrate nodes, upgrade plans, or switch production routing to make the matrix appear clean.

## Historical limitations and blockers (2026-12-26)

The observations below belong to the isolated-candidate period. In particular, the production routing and registry statements were superseded by later events; see the latest acceptance sequence and [deployment guide](../deployment/altare/README.md).

- Per-run cleanup is not implemented; the campaign database and Redis namespace contain smoke/failed-run workload history and must not be described as reset between runs.
- A loopback-only evaluator provisioning window was verified, then evaluation was disabled before the listener became public. The current public-demo candidate returns readiness 200, keeps diagnostics protected (401), and does not register actor generation (404). It is running under a manually launched supervisor; sandbox-boot autostart and host stability remain unverified.
- Two 50-order workload attempts missed 30 and 23 heartbeat deadlines; a third slot failed before workload execution when its SSH tunnel was down.
- The sandbox stopped again after recovery and a further workload attempt; operational stability is not established.
- GHCR publishing permission remains unresolved and PR #1 has a failed image-publish check.
- Altare shutdown cause and supported automatic sandbox recovery remain unconfirmed; a manual sandbox start did not start the application supervisor.
- Hikari/PostgreSQL cold-run contention was measured historically; no new benchmark comparison exists.
- Production frontend routing still points to Render. No cutover was authorized or performed.

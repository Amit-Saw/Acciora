# ACC-045 — Runtime and Deployment Root-Cause Analysis

**Latest update:** 2026-12-27. The evidence review below was written on
2026-12-26 and describes earlier incidents/candidates. It is retained as
historical analysis, not as the current deployment state.

The later production-targeted Altare sequence used release
`6be1d7247caf3ee13d086f615fa904913b232ec5`. A one-order E2E flow passed; the
following 100-order workload failed with 71/100 delivered, 12,515 HTTP 502
responses, and 156 missed heartbeat deadlines. Altare became unavailable
during/after the run; after a manual sandbox start and bounded launcher
invocation, readiness returned HTTP 200 with one Java and one Redis process.
The provider-side stop cause remains unknown. This later observation does not
identify a root cause or establish sustained stability. Details are in
[BENCHMARK.md](../../docs/BENCHMARK.md) and [PLAN.md](../../docs/PLAN.md).

No later 200/300 workload followed the Dec 27 failure. A separate 200-order
failure from Dec 26 is documented below. This analysis does not authorize a
production cutover, rerun, or infrastructure change.

## Executive finding

No single root cause explains all observed failures. The evidence separates into
four different classes:

1. **Confirmed lifecycle gap:** starting the Altare sandbox did not start the
   native application supervisor. After explicitly starting the existing
   supervisor, the one JVM remained healthy across an SSH disconnect/reconnect.
   Altare documents that sandbox restart stops processes and that it does not
   provide systemd. SSH logout itself is therefore not the cause of process
   termination. The provider-side reason for prior sandbox stops remains
   unknown.
2. **Observed workload symptom, mixed contributors now evidenced:** two
   corrected candidate 50-order reports delivered all orders without HTTP or
   integrity failures, but missed 30 and 23 strict heartbeat deadlines. The
   simulator schedules synchronized heartbeat batches and records an
   in-flight heartbeat from the previous tick as a missed deadline. Timestamped
   application diagnostic snapshots aligned to the miss batches show varying
   server conditions: one batch occurred with Hikari at 15/15 and four waiters,
   while another occurred with the pool idle and low dependency round-trip
   times. This supports a client-side synchronized-batch/in-flight mechanism
   and intermittent server pressure, but does not quantify their causal shares
   or rule out network and scheduling delay.
3. **Historical backend contention, distinct from current evidence:** prior
   diagnostic runs measured a full 15-connection Hikari pool and acquisition
   waiters/timeouts. Coarse application-log snapshots now show pool saturation
   near one corrected-run miss batch, but not the same state near another.
   Historical timeout measurements therefore cannot be promoted to the root
   cause of all current deadline misses.
4. **Confirmed GHCR push authorization failure:** the image built and push
   authentication began, but registry upload failed with
   `permission_denied: The requested installation does not exist`. The
   workflow already requests `packages: write`; package/repository access
   linkage is a plausible explanation but the exact missing installation
   setting was not observable from the run.

Before the subsequent startup recovery attempt, a bounded observation ended
with one supervisor, one JVM, readiness
HTTP 200, a 1.25-CPU cgroup quota, a 2-GiB memory limit, and zero current-cgroup
OOM counters. These point-in-time counters do not prove the sandbox was not
previously terminated by its host, and the unauthenticated Redis probe was
rejected (`NOAUTH`), so it says nothing about Redis availability.

A subsequent read-only access check still found health/readiness HTTP 200.
Actuator metrics and `/api/admin/diagnostics` each returned 401 without a
credential; no admin credential was available, so no new live snapshot was
collected through those endpoints. However, timestamped snapshots already in
the authorized sandbox application log were later matched to the retained
heartbeat miss timestamps. After GitHub browser sign-in, the account's
Packages page showed no listed packages and the expected `acciora-backend`
settings URL returned 404. This is consistent with the initial publication
never completing, but does not explain why the first push failed. CLI package
listing returned 403 because the available credential lacks `read:packages`.
These access boundaries leave current pool metrics and package-level settings
unverified.

### Bounded heartbeat correlation (2026-12-26)

The retained reports and timestamped server log were correlated without
restarting the sandbox or sending workload. The first 50-order run recorded
miss batches of 16, 5, and 9 riders. Nearest diagnostic samples (within about
1.3 seconds) showed, respectively: Hikari 7/15 active with no waiters and
25.68-ms database / 94.54-ms Redis round trips; 12/15 active with no waiters
and 127.02-ms / 60.78-ms round trips; then 15/15 active with 4 waiters and
141.40-ms / 60.57-ms round trips. The third 50-order run's 23-rider miss
batch aligned within 0.5 seconds of a sample showing Hikari 0/15 active, no
waiters, 29.01-ms database / 5.78-ms Redis round trips, and process CPU
utilization about 0.75. Thus Hikari saturation is present near one miss batch,
but cannot explain all misses. The reports also show heartbeat start-delay
p95s of 2.950 and 2.797 seconds, with maximums of 4.151 and 4.905 seconds,
and overlapping batches (3 and 1, respectively). These are material simulator
scheduling delays under synchronized 100-rider traffic. Snapshots are
coarse-grained and cannot assign individual heartbeat latency to server,
network, and simulator queue time; no causal share or single root cause is
claimed.

### Post-analysis public-demo update (2026-12-26)

After the owner selected public-demo mode, the isolated candidate was restarted
with `SERVER_ADDRESS=0.0.0.0` and `EVAL_ENABLED=false`. Public readiness returned
200; unauthenticated admin diagnostics and Actuator metrics returned 401, and
`POST /api/eval/actors` returned 404. A local Vite frontend pointed at the
candidate completed its CORS/login request path with a deliberately invalid
credential; the candidate returned 401 and the UI displayed its normal
credential error. A separate synthetic customer registration returned 201 and
sign-in succeeded; restaurant discovery returned HTTP 200. One ₹10 synthetic
order was created (`POST 201`) and retrieved (`GET 200`). One valid signed test
webhook returned `200 PROCESSED`; a subsequent detail read showed payment
`PAID`, while order status remained `PLACED`. Restaurant acceptance and
delivery were not attempted. At 17:14 UTC the same supervisor/JVM
pair had been up for about 15 minutes with local and public readiness 200; no
workload was active. The sandbox itself was not stopped/rebooted, so this does
not establish sandbox-boot recovery or workload stability.
Vercel Production was left unchanged. A branch-specific Preview
`VITE_API_BASE_URL` was added for `perf/remediation-and-feasibility`, and its
redeployment (`f31HhipyzTAeLdwXqpjobbQHkuoN`) is Ready. The Preview login request
reached Altare (`OPTIONS 200`, deliberate invalid-credential response `401`);
the Production bundle still targets Render. The application supervisor was
relaunched to apply the CORS change; the sandbox itself was not stopped/rebooted.
Host stability under workload and sandbox-boot application recovery remain
unverified.

### Startup recovery attempt (2026-12-26)

Altare's Startup page initially held `./.sandbox/start.sh`; a read-only search
found no such file on the running sandbox. The setting was changed to a
foreground `flock`-guarded `/opt/acciora/run.sh` invocation, which Altare saved
with HTTP 200. One restart/start attempt failed: the console reported that
`/opt/acciora/supervisor.lock` could not be created because `/opt/acciora` did
not exist, followed by “Server exited before startup completed.” The sandbox is
now stopped, SSH refuses connections, and the public API is unavailable. This
suggests the application files under `/opt` are not present in the booted
filesystem; their persistence and any backup under `/root` or `/home` could not
be inspected while stopped. Redis data was configured under
`/opt/acciora/redis-data`, so its post-restart availability is unverified.
Neon was not reset. No further restart was attempted.

## Evidence-backed root-cause table

| Area / symptom | Classification | Evidence | What it does not establish |
|---|---|---|---|
| Sandbox starts but app is absent | **Confirmed lifecycle gap** | After an Altare console start, SSH was available but no supervisor/JVM was present and loopback readiness failed. Launching the existing supervisor produced readiness `UP`. Altare docs state processes stop on sandbox restart and there is no systemd. | Why Altare stopped the sandbox previously; whether provider maintenance, host pressure, policy, or another platform event caused it. |
| App dies when SSH disconnects | **Not supported by controlled observation** | After the supervisor was started with `nohup`, a separate SSH reconnect found one supervisor, one JVM, and readiness HTTP 200. | Survival across a sandbox stop/restart; only SSH-session loss was tested. |
| Third scheduled slot could not start | **SSH tunnel unavailable before workload** | The retained slot failed before actor provisioning with `fetch failed`; the SSH tunnel was unavailable. | Backend behavior under that slot or any workload outcome; it is not a simulator workload failure. |
| Repeated Altare sandbox stops | **Observed, root cause unconfirmed** | Prior records include SSH refusal and sandbox-level stop observations. Provider activity showed power events but no stop reason. The current run's memory cgroup has `oom=0`, `oom_kill=0`; current counters are not historical. | OOM, host eviction, user action, idle policy, or provider instability as the cause. Settings page showed “Pause when idle” inheriting Team default off; this only excludes that configured feature at the time checked. |
| Strict heartbeat misses | **Observed symptom; mixed contributors evidenced** | The two 50-order reports record 30 and 23 missed deadlines, respectively, while delivering 50/50 with zero HTTP failures and zero integrity violations. Simulator default uses a 5-second interval, concurrency 32, and non-staggered synchronized batches; overlapping batches count riders whose previous heartbeat is still in flight. Coarse server snapshots show Hikari 15/15 plus four waiters near one batch, but idle Hikari and low dependency latency near another. | Per-request server/network timing, the exact simulator queue contribution for each miss, and causal shares. |
| Hikari/PostgreSQL bottleneck | **Confirmed in earlier diagnostics; not attributed to the 50-order pair** | Prior records show 15/15 Hikari active, 54–87 pending, and acquisition timeouts in a cold run. Hikari is configured with a max pool of 15 by default. | That the same pool state occurred in the two retained 50-order runs, or that increasing the pool would improve results. |
| Redis as the dominant bottleneck | **Not established** | Earlier timers were comparatively small; Redis and PostgreSQL are distinct dependency paths. The new reconnect check's unauthenticated Redis `PING` returned `NOAUTH`, which is expected without credentials. | Current Redis health, command volume, eviction behavior, or contribution during heartbeat misses. |
| Request amplification | **Measured external HTTP amplification** | The two 50-order reports record 13,398 and 11,195 successful external HTTP requests: 267.96 and 223.9 requests/order. The simulator contains 100 riders with 5-second location updates and 1-second offer polling. | PostgreSQL query count, Redis command count, SSE message count, or server-internal work. These are not external HTTP requests. |
| CPU/memory pressure | **Historical pressure; current snapshot bounded only** | Prior run evidence includes a 1.25-core quota and 134.8 cumulative throttled seconds in one 150-second window. Current point-in-time cgroup shows `cpu.max=125000 100000`, 2 GiB memory max, no current OOM events. | Peak utilization for the two 50-order runs or a causal link from throttling to each missed heartbeat. |
| Cold startup / readiness | **Observed lifecycle exposure; workload impact plausible** | The sandbox start did not auto-start the supervisor; readiness became UP after manual launch and approximately 86 seconds in the bounded check. Earlier runs associate cold starts with a higher miss count, but no matched cold/warm experiment was run here. | That startup warm-up alone causes heartbeat misses or that a readiness probe would prevent them. |
| Public API reachability | **Was public; currently unavailable** | Public readiness returned 200 during the demo check. A later boot attempt failed because `/opt/acciora` was absent, and the sandbox is now stopped. | Current API availability, persistence of the app/Redis files, stable host operation, or a public evaluator route. |
| Vercel frontend target | **Production remains on Render; candidate Preview targets Altare** | Production bundle still contains `acciora-backend.onrender.com`; branch-specific Preview variable and redeployment point only `perf/remediation-and-feasibility` at the Altare candidate. | A production cutover, successful authenticated user flow, or workload acceptance. |
| GHCR publishing | **Registry push authorization failure confirmed** | Run `51965661981` built the image and failed during push with `permission_denied: The requested installation does not exist`; workflow declares `packages: write`. | Whether the package is linked to this repository, whether Actions access is explicitly granted, or what exact installation object is missing. |
| GHCR package presence | **Target package not currently visible** | Signed-in account Packages page has no package entries; expected package settings URL returns 404. | Why the initial push was rejected. A missing package is compatible with a failed first publication, not proof that absence caused the denial. |
| Access to live runtime diagnostics and GHCR settings | **Restricted; no bypass attempted** | Health/readiness return 200, while metrics and admin diagnostics return 401 without authorization. CLI package listing returns 403 because token lacks `read:packages`; package-specific settings are absent/404. | Current Hikari, PostgreSQL, Redis runtime state or access settings for a package that is not present. |
| Business integrity | **No violations in retained workload reports** | Both 50-order runs completed 50 deliveries with zero reported integrity violations; smoke completed 10/10. | Campaign acceptance, NFR compliance, capacity limit, or absence of all possible defects. |

## Direct answers to 13 diagnostic questions

1. **What is running, and where?** The diagnostic target is the native Altare
   Ubuntu sandbox, with the candidate listening on loopback port 28683 and
   reached through SSH forwarding. The corrected candidate metadata is in
   `docs/BENCHMARK.md`; this is not a production cutover.
2. **Did the sandbox start the backend automatically?** No. After the console
   started the stopped sandbox, the supervisor and JVM counts were zero and
   loopback readiness was unavailable. The existing `/opt/acciora/run.sh` had
   to be started explicitly.
3. **Did SSH-session loss explain either process termination or the third
   slot?** Not in the bounded test: after starting the supervisor with `nohup`,
   a later SSH session observed the same single supervisor/JVM and readiness
   HTTP 200. The third scheduled slot was a separate pre-workload SSH-tunnel
   outage (`fetch failed` before actor provisioning), not a measured backend
   workload failure.
4. **Why did Altare stop during previous runs?** Unknown. The console activity
   timeline had no stop reason. Current cgroup OOM counters are zero, but they
   are not historical evidence. Do not label this OOM or provider eviction.
5. **Is idle pausing responsible?** The setting observed in Altare was “Pause
   when idle: Team default (off).” This makes the configured idle-pause feature
   unlikely for that setting snapshot, but does not explain prior stops or rule
   out other platform events.
6. **Why were heartbeats missed?** The misses are verified, but the cause is
   not fully identified. A synchronized 100-rider batch and a concurrency-32
   simulator limiter are a plausible client scheduling/queueing contributor.
   No aligned server measurements for the retained runs establish the rest.
7. **Was Hikari saturated in the retained 50-order runs?** Not measured for
   those runs. Saturation was observed in previous diagnostics (15/15 active,
   54–87 waiters, and acquisition timeouts); it must not be assumed to have
   recurred here.
8. **Was PostgreSQL or Neon slow?** No query-level or aligned database timing
    series was captured for these 50-order reports. Earlier connection-pool
    pressure and Neon cold-start observations are historical evidence, not a
    current-run causal diagnosis. The live diagnostics endpoint requires an
    ADMIN credential, which was not available; no protected endpoint was
    bypassed.
9. **Was Redis the cause?** Not established. Earlier Redis timers were
   comparatively small. The new probe was unauthenticated and returned
   `NOAUTH`; no valid Redis health result was collected in this bounded check.
10. **How much request amplification occurred?** 267.96 and 223.9 external
    HTTP requests/order in the two runs (13,398 and 11,195 total). These totals
    exclude database, Redis, scheduler, and SSE operations.
11. **Is public traffic routed to the candidate?** The owner-approved demo
     listener and `perf/remediation-and-feasibility` Preview now reach Altare;
     evaluator actor generation remains disabled. The Production frontend
     bundle still targets Render, and no Production variable or deployment was
     changed.
12. **Why did GHCR publishing fail?** The image build succeeded and the push
    failed with `permission_denied: The requested installation does not
     exist`. The workflow has `packages: write`. The authenticated owner
     Packages page has no entries and the expected settings URL is 404, so the
     target package is not currently visible and likely was never successfully
     published. That does not establish why the first push failed; the CLI
     package-list request also returns 403 without `read:packages`.
13. **Does any of this establish acceptance or a safe cutover?** No. The 25-run
    campaign remains incomplete; two 50-order runs missed heartbeat deadlines.
    No NFR, maximum workload, stable-host, or production-cutover claim follows.

## Hypothesis register

| Hypothesis | Status | Evidence needed to close |
|---|---|---|
| Altare host/platform event caused the previous sandbox stops | Open; plausible | Provider support/activity termination reason or host-level event records correlated with each stop. |
| Idle-pause feature caused the stops | Unlikely for observed settings; not fully proven historically | Timestamped settings/event records covering each stop. |
| Client synchronized heartbeat scheduling contributed to misses | Plausible | Simulator queue/start/completion timelines correlated with server request and resource metrics on the same run. |
| Hikari/PostgreSQL contention caused the retained 50-order misses | Unproven for those reports | Hikari active/idle/pending/acquire timers plus PostgreSQL waits/queries captured in a matching workload window. |
| CPU throttling materially contributed to heartbeat misses | Plausible based on prior windows only | Per-run cgroup CPU deltas and server metrics aligned to each missed deadline. |
| GHCR initial push failed because package-level access/linkage was missing | Plausible, not verified; package currently absent | Initial push log plus absent package page; inspect actual workflow/package authorization via an authorized token or GitHub support evidence. Do not assume absent-package state alone is the root cause. |

## Sources and applicability

| Source | Relevant point | Applicability |
|---|---|---|
| Altare, [Sandboxes](https://docs.altare.gg/sandboxes), “Run your apps” and “Pause when idle” | Apps persist after logout; stopping/restarting a sandbox stops processes; no systemd; idle pause is a separate configurable feature. | Directly relevant to the native sandbox lifecycle observation. |
| Linux kernel, [Control Group v2](https://docs.kernel.org/admin-guide/cgroup-v2.html), `cpu.max`, `cpu.stat`, and `memory.events` | Defines CPU quota/throttling and memory/OOM event counters. | Explains what the sampled counters mean; does not identify a provider-side historical stop. |
| Oracle, [Java 25 `java` command](https://docs.oracle.com/en/java/javase/25/docs/specs/man/java.html), container support options | JVM can detect container CPU and memory limits when container support is enabled. | General runtime behavior only; no evidence that JVM sizing caused the observed sandbox stop. |
| Spring Boot, [Actuator metrics](https://docs.spring.io/spring-boot/reference/actuator/metrics.html), DataSource metrics | Documents datasource active/idle/max gauges and Hikari-specific meters. | Shows the server-side metrics needed for a correlated future run; not proof that a meter was captured in these reports. |
| HikariCP, [configuration README](https://github.com/brettwooldridge/HikariCP/blob/dev/README.md), `maximumPoolSize` and `connectionTimeout` | A full pool makes callers wait up to the connection timeout; max size is environment-dependent. | Supports interpreting historical pool wait evidence, not choosing a new pool size. |
| PostgreSQL, [Monitoring Database Activity](https://www.postgresql.org/docs/current/monitoring-stats.html), `pg_stat_activity` | Exposes backend activity and current query state. | Useful for future aligned database diagnosis; no such per-query series exists for the retained 50-order runs. |
| GitHub, [Publishing and installing packages with Actions](https://docs.github.com/en/packages/managing-github-packages-using-github-actions-workflows/publishing-and-installing-a-package-with-github-actions) and [About package permissions](https://docs.github.com/en/packages/learn-github-packages/about-permissions-for-github-packages) | `GITHUB_TOKEN` needs package write permission; granular packages may also require explicit workflow repository access. | Workflow declares `packages: write`; target package is currently absent from the signed-in account Packages page, so its access settings do not exist to inspect. |
| Vercel, [Managing environment variables](https://vercel.com/docs/environment-variables/managing-environment-variables) | Changes apply to new deployments; redeploy is needed. | Relevant because frontend `VITE_API_BASE_URL` is build-time configuration; no cutover was made. |
| Repository, `simulator/lib/config.js` and `simulator/lib/workflow.js` | Default 5-second location interval and concurrency 32; synchronized heartbeat batches count missed in-flight riders. | Directly explains how the simulator records and can amplify deadline misses, without proving the server-side root cause. |

## Retained evidence and limits

- Sanitized bounded observation: `benchmarks/diagnostics/`.
- Protected live runtime diagnostics and GHCR package settings could not be
  inspected with the available credentials; no access-control bypass or
  credential change was attempted.
- Workload evidence and per-request reports: `benchmarks/results/` and
  `docs/BENCHMARK.md`.
- Current runtime snapshot is one point in time, collected after manual
  supervisor launch; it is not a host event log.
- No benchmark campaign, database reset, Redis flush, public evaluator route,
  infrastructure purchase, or production cutover was performed. A Preview-only
  redeployment was made after owner approval.
- No charts are produced because there is no aligned time series.

## Safe next actions

1. Obtain provider-side stop/termination reason before attributing prior
   sandbox stops.
2. Keep future workload experiments separate and authorized; correlate each
   simulator heartbeat timeline with Hikari, PostgreSQL, Redis, cgroup, and
   process-lifecycle telemetry.
3. Inspect GHCR package linkage/Actions access in GitHub settings before
   changing workflow permissions or credentials.
4. Do not change Vercel routing until separate owner approval and all deployment
   and acceptance gates are satisfied.

### Mandatory 200-order Altare failure: 2026-12-26

The retained mandatory report and timestamped server diagnostics provide stronger
evidence for this incident, while still not establishing why Altare stopped the
sandbox:

- The run began at `20:53:34.721Z`. Its first recorded heartbeat HTTP 502 was
  `20:56:45.286Z`. Altare's Activity page shows a System power event at about
  02:26 local time (UTC+05:30), aligned with the onset of the 502 period. The
  sandbox was manually started at `21:06:40Z`; public readiness returned at
  `21:11:45Z`. This confirms a sandbox-level interruption during the workload,
  not merely an application response slowdown. The Activity entry does not
  expose a termination reason.
- The last application diagnostic samples were at `20:56:40Z`, about five
  seconds before the first recorded 502. During load, cgroup CPU was limited to
  1.25 cores and cumulative throttled time rose from 13.35 seconds before the
  run to 152.47 seconds. Process CPU usage was about 0.42–0.52 in the last
  samples, while JVM threads reached 145. This is evidence of material CPU
  quota pressure, but not proof that CPU pressure triggered the provider's
  sandbox stop.
- Hikari reached 15/15 active connections with as many as 89 pending waiters
  early in the run. Near the final samples it was 10/15 active with no pending
  waiters. Recorded database round trips reached about 2.0 seconds and Redis
  round trips reached 3.37 seconds. These are workload-period pressure signals,
  not a complete explanation of the later 502s.
- The last observed application memory usage was about 893 MB against a 2 GiB
  cgroup limit. After the sandbox restarted, `memory.events` showed zero
  `oom`/`oom_kill` events. Those post-restart counters cannot rule out a
  historical host-side event, but the available evidence does not support
  claiming an application OOM.
- The simulator report records a peak request backlog of 198, up to 69
  outstanding requests, 105 missed heartbeat deadlines, and 9,961 HTTP 502s.
  The run ended with 154 delivered, 1 picked up, and 45 ready orders. Database
  reconciliation found no duplicate active assignments or rider counter
  mismatches.

**Assessment:** The 200-order failure has at least two evidenced layers:
significant resource/dependency contention under the workload, followed by an
Altare sandbox interruption that generated widespread 502s. CPU throttling and
database-pool pressure plausibly contributed to request latency and missed
deadlines. The provider-side reason for stopping the sandbox remains unknown;
neither OOM nor an Altare policy/host event is confirmed. No clean 300-order
campaign should be inferred from or started against the unfinished run state.

# Acciora on Altare

> Current deployment uses an Altare native Ubuntu sandbox, not the Docker App
> workflow below. The Docker App route remains documented as an unprovisioned
> alternative and is blocked by registry package permissions.

## Verified native sandbox candidate

The isolated candidate `acciora-production` runs Ubuntu 24.04 in Dallas with
native Redis 7 and the Java 25 runtime. Its public HTTPS endpoint is
`https://acciora-api.go.altare.global`, forwarding to backend allocation port
28683. Redis data is stored under `/opt/acciora/redis-data`; the backend,
environment file, and supervisor are under `/opt/acciora/`.

**Stabilization review:** The workload results below are simulator passes, not
final submission acceptance. The runs did not all start from independently
verified clean conditions, and the 300-order passes were not consecutive.
PR #1 also has a failed image-publishing check. The corrected nearest-first
reservation implementation is locally verified but is not deployed to this
candidate. See `docs/PLAN.md` and `docs/BENCHMARK.md` for the remaining
deployment, recovery, and benchmark blockers.

This candidate is **not approved for production cutover**. Its account pool was
raised at no cost from 120% to 125% CPU (1.25 cores); the candidate is currently
at that 125% allocation. On the isolated clean Neon branch
(`acciora-acc045-clean-20261226`, database `acciora_eval`, Redis namespace
`acciora:acc045-clean-20261226`), the final build (JAR SHA-256
`66221802dcd01fd8b235486f315f5ef7029236ddab60baceb9f3abf634ac921e`) completed
three consecutive clean 200-order mandatory runs (200/200 delivered, zero
missed heartbeat deadlines, zero HTTP failures, zero integrity violations;
93.3–98.5 s) and three clean 300-order evaluation runs (300/300 delivered;
137.8 s, 143.5 s and 293.0 s post-restart). Genuine Groq inference through the
support API (`openai/gpt-oss-20b`, Spring AI tool calling) was verified
deployed; see `docs/PLAN.md` (ACC-045 final follow-ups) for the full evidence,
including offer-expiry remediation. The backend defaults to a 15-connection
Hikari pool (`DB_POOL_MAX_SIZE`). Known residuals: cold-process first-minute
runs miss heartbeat deadlines, and the us-dal02 sandbox stopped at platform
level three times under sustained load (supervisor does not autostart on
sandbox boot; relaunch `/opt/acciora/run.sh`). Evaluation mode was disabled
after testing (`EVAL_ENABLED=false`); enable it only in an evaluator-owned
deployment. Render and Vercel remain unchanged.

### Free CPU ceiling and Bolt options

The Altare console confirmed this account's Always Free pool is 125% CPU, with
all 125% assigned to this app after the no-cost allocation change. The current
platform resource page documents a 150% Free pool, while the account dashboard
and the Altare help article show 125%; use the account dashboard as the effective
limit for this existing team.

Official prices are 148.5 Bolts per permanent +50% CPU upgrade. Reaching a
200% app allocation from the current 125% pool requires two upgrades (297 Bolts
total, creating a 225% pool and leaving 25% unassigned). The team balance is
138.75 Bolts, 158.25 short. No purchase or payment method was used. Altare
documents free daily rewards of 13.33–20 Bolts and AFK earnings of up to 30
Bolts/day; reaching 297 solely from the current balance therefore takes at
least four days even at the documented maximum daily earn rate.

Official references:

- [Altare resources and limits](https://docs.altare.gg/platform/resources)
- [Altare Bolts and store prices](https://docs.altare.gg/platform/bolts)
- [Daily rewards](https://altare.gg/en/help/billing/daily-rewards-and-streaks)
- [Free Bolt earning](https://altare.gg/en/help/billing/earn-free-credits)

Altare Docker Apps run **one** `linux/amd64` image with one port, an optional
persistent data folder, encrypted variables and automatic HTTPS. Docker
Compose and multi-container apps are not supported, and GitHub App Hosting
has no Java runtime, so the supported deployment is the single published
image in `backend/Dockerfile.altare`: the Spring Boot backend plus a
co-located Redis 7 process started by `backend/docker-entrypoint.altare.sh`.
Redis binds to loopback only (`127.0.0.1`), requires an ephemeral generated
password unless `REDIS_PASSWORD` is set, uses AOF `everysec` plus hourly
RDB snapshots in the data folder (`/data`), a 256 MB `noeviction` cap, and
the entrypoint always sets `REDIS_URL` to that loopback instance. PostgreSQL
remains the existing Neon database; Flyway runs `validate` on boot and does
not reapply completed migrations.

## Publish the image

`.github/workflows/publish-backend-image.yml` builds and pushes
`ghcr.io/amitsaw/acciora-backend:<commit-sha>` (and `staging`) on pushes to
`main`/`perf/remediation-and-feasibility` touching `backend/**`, or manually
with **Run workflow**. Pin the Altare app to the SHA tag, not a moving tag.

## Create the app

Console → Apps → New app → **Docker image**:

- Image: `ghcr.io/amitsaw/acciora-backend:<commit-sha>` (Check must succeed)
- Port: `8080`; Data folder: `/data`; Start command: empty (image entrypoint)
- Name: `acciora-production`; Region: Portland, Oregon (closest free region
  to the current Oregon Render service); resources: the full free pool
  (4 GiB RAM, 125% CPU, 15 GiB disk) unless Bolts upgrades raise CPU first.
- Update automatically: off (deploys are pinned by SHA).

Variables (encrypted; set secrets in the console, never in Git):

| Variable | Value |
|---|---|
| `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD` | Existing Neon values |
| `JWT_SECRET`, `PAYMENT_WEBHOOK_SECRET` | Existing values |
| `AI_API_KEY`, `AI_MODEL`, `AI_MODEL_PROVIDER`, `AI_TIMEOUT_SECONDS` | Existing Gemini values |
| `CORS_ALLOWED_ORIGINS` | Existing frontend origin(s) |
| `REDIS_NAMESPACE` | `acciora:altare` (isolates staging keys/streams) |
| `DISPATCH_STREAM_MAX_LENGTH` | `200` |
| `EVAL_ENABLED` | `false` (enable only for workload runs, then disable) |
| `JAVA_TOOL_OPTIONS` | `-XX:MaxRAMPercentage=55` |

Do not set `REDIS_URL` or `REDIS_PASSWORD` yourself; the entrypoint owns them.

## Verify, then cut over

1. App logs show Redis ready and Spring Boot started; `https://<app>.go.altare.global/actuator/health` is UP and `/docs` loads.
2. Run the simulator smoke, then the unmodified mandatory (200) and
   evaluation (300) workloads with `EVAL_ENABLED=true`
   (`--allow-remote`, signed with the existing webhook secret).
3. Only after both pass with zero integrity violations, update Vercel's
   backend URL. Keep Render untouched until then.

**Rollback:** point Vercel back at `https://acciora-backend.onrender.com`;
stop (do not delete) the Altare app if needed. The Neon schema and the
Render/Redis deployment are unchanged by staging.

## Native sandbox production cutover and rollback (owner approval required)

Observed on 2026-12-25 (candidate at 125% CPU / 2 GiB, parent Neon database,
evaluation mode disabled). The deployed JAR SHA-256 matches the local build
artifact; this comparison alone does not establish source-commit provenance.

- Local and public health/readiness, OpenAPI and Swagger return 200; protected
  admin endpoints reject unauthenticated requests.
- Automatic restart verified by controlled kills: Java-only restart recovered
  health in 47.3 s with Redis untouched; full Redis+Java stack restart
  recovered in 84.6 s with the same 2,216 Redis key count (AOF enabled,
  RDB/AOF status ok, `noeviction` persisted). The supervisor restarts the
  stack in 2 s after an exit and health returned without manual intervention.
- Warm-up: no startup warm-up code was added. A post-restart smoke can check
  basic functionality but is not demonstrated to prevent cold-load deadline
  misses. Pool initialization and JVM warm-up are possible contributors, not
  established sole causes.
- Offer acceptance revalidates state under locks and has several conflict
  codes, including expired offers and unavailable riders. Saved workload
  summaries do not identify the causes of the observed 409 responses; zero
  integrity violations do not establish that every response was expected.
- Previous Gemini key: model listing succeeded from another region, but calls
  from this sandbox's egress IP returned
  `FAILED_PRECONDITION: User location is not supported for the API use`.
  That provider restriction blocked verification of live Gemini on Altare;
  actual application fallback behavior requires separate end-to-end verification.
  Google lists the United States as an available region, so the precise cause
  of this rejection is not established by the public IP's reported location.
  Google notes that model-list success does not establish inference eligibility.
  The replacement credential currently configured as `AI_API_KEY` was not
  accepted by Groq's models endpoint (HTTP 403) or xAI's models endpoint
  (HTTP 400, incorrect key). No provider configuration was changed and no
  inference request was sent. Confirm the replacement credential is installed
  in the active Altare environment before retrying, without sharing it in logs
  or chat.
  If Groq is the intended provider, its current Free Plan limits include
  `openai/gpt-oss-20b` (10 RPM, 100 RPD, 8K TPM, 200K TPD); Groq lists that
  model as supporting local function calling. These limits and capabilities
  do not establish that the configured key is Groq or that inference works.
  See [Groq rate limits](https://console.groq.com/docs/rate-limits),
  [supported models](https://console.groq.com/docs/models), and
  [tool use](https://console.groq.com/docs/tool-use/overview).

Cutover steps (only after owner approval):

1. Confirm Altare environment parity with Render without exposing values:
   parent Neon `DATABASE_*`, `JWT_SECRET`, `PAYMENT_WEBHOOK_SECRET`,
   `AI_API_KEY`/`AI_MODEL`/`AI_MODEL_PROVIDER`, and `CORS_ALLOWED_ORIGINS`
   covering the Vercel production origin. Determine approved evaluator access
   and security controls before changing `EVAL_ENABLED`; it is currently false.
2. Check runtime diagnostics show no pending dispatch jobs before switching.
   Render and Altare share the Neon parent database but have separate Redis
   instances. A frontend redeploy is not atomic for existing clients; resolve
   worker coordination, in-flight jobs, location freshness, and session
   compatibility across both backends before switching. Each outbox event is
   leased in PostgreSQL and delivered to one publisher's local Redis, while
   dispatch jobs themselves have a PostgreSQL lease that prevents two workers
   from holding the same job at once. The per-instance Redis streams and SSE
   fanout are still separate; the handoff must designate the event/stream
   owner, account for older clients and pending Redis messages, and reconcile
   due jobs from PostgreSQL. Do not assume Redis message transfer is durable.
3. In Vercel, set the Production `VITE_API_BASE_URL` to
   `https://acciora-api.go.altare.global` and redeploy (Vite embeds the value
   at build time). Keep Render and its environment untouched.
4. Verify end to end: frontend load, register/login, customer order,
   restaurant accept/ready, rider heartbeat/offer/pickup/deliver, SSE
   snapshot and live update, `/docs`, health, and a support question
   (including honest provider failure handling). Run a
   four-order smoke first if the candidate was recently restarted.
5. Observe at least 15 minutes: process stable, no restart loop or OOM,
   pending jobs draining to zero. Only then consider the cutover complete.

Rollback: set Vercel `VITE_API_BASE_URL` back to
`https://acciora-backend.onrender.com`, redeploy the frontend, and verify
health, login, dispatch, and tracking on Render. Coordinate workers and
in-flight Redis state before stopping either backend; do not delete candidate
data. Existing browser bundles and sessions may continue targeting Altare
until refreshed. Validate rollback and schema compatibility before cutover.

## Altare primary with Render standby (prepared 2026-12-27)

Target topology: Vercel frontend → **one** active backend. Altare is the
preferred primary (`https://acciora-api.go.altare.global`); Render
(`https://acciora-backend.onrender.com`) stays live as the manual rollback.
There is no per-request fallback, round-robin or traffic splitting.

Dispatch ownership uses `DISPATCH_ENABLED` (default `true`). Setting it to
`false` disables the outbox publisher, stream consumer, recovery scheduler and
offer-expiration scheduler, so a standby instance sharing the production
database cannot consume dispatch work. Each deployment keeps its own Redis
(Altare: local persistent Redis; Render: its managed Redis); only the active
instance's workers run, so its Redis owns GEO/streams/SSE for live orders.
PostgreSQL (Neon `acciora_submission`) holds durable orders, jobs, offers and
assignments across a switch; Redis ephemeral state (rider locations, unread
stream messages) does not transfer — riders re-ping within seconds and due
jobs are reconciled from PostgreSQL by the new owner's recovery scheduler.
Orders in flight at the switch moment may need rider location refresh before
dispatch resumes; they are not deleted.

Preparation state: Altare runs the current release against the isolated
`acciora_bench` database and namespace `acciora:acc045-bench-3ab5f47` for
testing. The recovery launcher accepts `--expected-database` (default
`acciora_bench`) plus `RECOVERY_EXPECTED_DB_HOST`,
`RECOVERY_EXPECTED_REDIS_NAMESPACE` and `RECOVERY_EXPECTED_JAR_SHA256`.

Cutover (owner approval required, in order):

1. Confirm Altare public readiness and deployed Git revision
   (`BOOT-INF/classes/build-info.properties` → `git.revision` in the JAR).
2. Stage Altare production config: submission database credentials/host,
   `DISPATCH_ENABLED=true`, production CORS for the Vercel origin. Update the
   Altare schedule to pass `--expected-database acciora_submission`, the
   production DB host/namespace expectations and the new JAR SHA-256.
3. On Render set `DISPATCH_ENABLED=false` and redeploy; confirm its readiness
   stays UP and its application log shows no dispatch consumption. Account
   for pending offers/jobs in the shared database before switching.
4. In Vercel set Production `VITE_API_BASE_URL` to
   `https://acciora-api.go.altare.global` and redeploy (build-time value).
5. Verify browser REST + SSE hit Altare (not the SPA fallback) and run a
   one-order smoke through delivery.

Rollback (manual, reverse ownership transfer):

1. Confirm Altare is actually unavailable or failing verification.
2. Stop Altare dispatch ownership first (`DISPATCH_ENABLED=false` + restart,
   or stop the app) so both workers never run against the shared database.
3. On Render set `DISPATCH_ENABLED=true` and redeploy; let its recovery
   scheduler re-signal due jobs from PostgreSQL. Riders must re-ping
   locations; unread Altare stream messages are abandoned, not replayed.
4. Set Vercel `VITE_API_BASE_URL` back to
   `https://acciora-backend.onrender.com`, redeploy, verify login, dispatch
   and SSE. Existing browser bundles keep targeting Altare until refreshed.
   Tokens issued by Altare are not valid on Render unless `JWT_SECRET`
   matches; evaluators regenerate actors after a switch.

## Limits found in the dashboard

Free pool at provisioning: 4 GiB RAM, 125% CPU, 15 GiB disk, 1 app slot;
Bolts balance 0. Reaching 200% CPU needs two +50% store upgrades
(148.5 Bolts each) earned after linking Discord; there is no payment method
on the account and none must be added for this deployment.

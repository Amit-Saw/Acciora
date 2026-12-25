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

This candidate is **not approved for production cutover**. Its account pool was
raised at no cost from 120% to 125% CPU (1.25 cores); the candidate is currently
at that 125% allocation. On a one-day, isolated child branch of the existing
Neon project, the final build passed warm-state acceptance: three consecutive
clean 300-order runs (300/300 delivered, zero missed heartbeat deadlines, zero
HTTP failures, zero integrity violations; 177.5–188.0 s) and five consecutive
200-order simulator passes (200/200 delivered, zero missed deadlines in the
passes; 126.4–136.3 s), after one transient single-tick host-stall failure.
Cold-process first-minute runs still miss heartbeat deadlines, and a few
duplicate-offer 409 rejections occur at peak; see `docs/PLAN.md` (ACC-045
diagnostic-first follow-up) for the full evidence. The backend now defaults to
a 15-connection Hikari pool (`DB_POOL_MAX_SIZE`). The isolated branch was not
used for production and the candidate was returned to the parent database URL
with evaluation mode disabled. Render and Vercel remain unchanged.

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

## Limits found in the dashboard

Free pool at provisioning: 4 GiB RAM, 125% CPU, 15 GiB disk, 1 app slot;
Bolts balance 0. Reaching 200% CPU needs two +50% store upgrades
(148.5 Bolts each) earned after linking Discord; there is no payment method
on the account and none must be added for this deployment.

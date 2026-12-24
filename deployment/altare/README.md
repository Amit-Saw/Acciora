# Acciora on Altare (Docker App)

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

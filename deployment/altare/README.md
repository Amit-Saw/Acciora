# Altare deployment status and operating notes

## Current state (verified 2026-12-27)

Altare is the primary backend and the Vercel Production bundle was verified to target `https://acciora-api.go.altare.global`. The running release observed after recovery was `6be1d7247caf3ee13d086f615fa904913b232ec5`, using database `acciora_submission` and Redis namespace `acciora:altare-prod`; dispatch was enabled. Render at `https://acciora-backend.onrender.com` is intended as a manual standby. Its environment was reported with `DISPATCH_ENABLED=false`, but the backend source does not bind that variable and scheduled outbox/dispatch workers are unconditional. Effective Render worker state and single-worker ownership are unverified; do not treat that variable as a safety fence. There is no automatic failover.

The final 100-order workload failed: 71/100 delivered, with 12,515 HTTP 502 responses and 156 missed heartbeat deadlines. Altare became unavailable during/after the run. An owner/manual sandbox start and the existing bounded recovery launcher were followed by readiness HTTP 200 and one Java plus one Redis process. The provider-side power-event cause is unknown. This does not prove sandbox-boot autostart, lasting stability, or safe workload capacity. Do not rerun a workload, reset data, change dispatch ownership, switch routing, restart/redeploy, or purchase resources without explicit owner authorization and a verified preflight. Preserve unfinished orders. Evidence: [benchmark](../../docs/BENCHMARK.md), [root-cause analysis](../../docs/ROOT_CAUSE_ANALYSIS.md), and [project status](../../docs/PLAN.md).

## Safe operational boundaries

- Verify the intended backend URL in the actual deployed Vercel bundle; `VITE_API_BASE_URL` is embedded at frontend build time. A dashboard setting alone does not prove what an existing bundle targets.
- Keep only the designated backend's dispatch worker enabled. The two backends have separate Redis instances even though they use the shared PostgreSQL database; do not assume Redis streams, location state, SSE fan-out, or in-flight work transfers during a cutover.
- Before any operation that depends on Render being passive, verify the actual worker state and obtain owner-approved fencing; the current `DISPATCH_ENABLED` environment variable is not consumed by the backend source.
- Treat rollback as a coordinated owner-approved routing/worker change. Existing browser bundles may continue to use their compiled target. Preserve database and Redis data; never use resets or flushes to make a deployment appear clean.
- Do not infer why the sandbox stopped from a 502, a current CPU sample, or current OOM counters. Obtain provider-side stop evidence before assigning cause.
- Keep deployment secrets in the provider's encrypted configuration. Never put credentials in this file, source control, command-line arguments, or unredacted logs.

## Deployment model and historical notes

The current service was operated as a native Ubuntu sandbox with a Java 25 backend and co-located Redis. Its bounded recovery launcher validates the expected JAR checksum, database host, and Redis namespace and avoids replacing an existing unready Java process. Manual recovery was observed on 2026-12-27; provider-triggered recovery while the sandbox is stopped and sustained stability have not been verified.

A single-image Docker App design is also described in the repository history and earlier revisions of this guide. That design packaged the backend with Redis and used a persistent data directory. It was an alternative, not the deployment verified by the final acceptance. An earlier GHCR authorization failure is recorded; a later corrected image-publishing run succeeded, but this does not make the Docker route the current deployment or a verified rollback. Consult the current workflow and provider state before any approved deployment work.

The following are historical, not current cutover instructions:

- The Dec 26 isolated ACC-045 candidate used a separate benchmark database/Redis namespace and a Preview-only Vercel target. Those results are kept separate from the Dec 27 production-targeted workload.
- Earlier procedures proposed switching Vercel to/from Render after workload gates. They do not authorize a new switch and do not reflect current routing.
- Old resource prices, CPU allocations, provider UI labels, and registry status are time-sensitive observations; reverify them with the provider before relying on them.

## Evidence and next step

The provider-side cause of the sandbox power event and the reliability of recovery/autostart remain open. The next safe step is to obtain the provider's event/termination reason and verify recovery behavior without changing routing or dispatch ownership. Do not perform another benchmark until explicitly authorized, preflighted, and separated from unfinished production data.

# InstaBox candidate deployment (historical)

This is a historical, unprovisioned isolated deployment candidate, not the active deployment or an approved cutover plan. Current deployment and rollback boundaries are in the [Altare guide](../altare/README.md). Provider availability, pricing, and account requirements may have changed.

## Historical blocker (2026-12-24)

The Free-plan account had no machines, and creating the first sandbox was gated by InstaBox's free-plan card
check for accounts created after 2026-12-23:

> "Add a card before you create a sandbox on the free plan … (no charge; your
> bank confirms it with 3D Secure)" — dashboard toast on create attempt.

No card details were submitted by the agent. **Owner action:** add the card in
the dashboard banner (https://dashboard.instabox.sh/card), then resume from
step 2 below. Everything after machine creation is prepared and scripted here.

## Verified account facts

- Plan: Free — "One free sandbox, never billed"; size is fixed at
  **4 vCPU / 8 GiB / 20 GiB** (the plan's only allowed spec; 20 GiB `/data`).
- Quota at verification: 0/1 machines, 0/50 starts this hour, 0/100 today (UTC).
- Cost while running: $0 (included). Paused/stopped: $0. Egress allowance
  100 GiB/month; outbound bandwidth cap 50 Mbit/s after an initial burst.
- Lifecycle (Free): idle pause after 30 min (fixed); public-URL requests wake an
  idle-paused machine and wait for resume. A *manual* pause/stop does **not**
  wake from a URL (503 until `instabox resume`/`start`). Max run starts at
  120 min and extends with use up to 480 min; after a max-run pause a cooldown
  of 5–20 min (1st), 60–75 min (2nd) or 120–135 min (3rd+) blocks all wakes.
- Template `agent-browser` includes Docker (machine user is in the `docker`
  group) and OpenJDK 21; the backend image builds with Temurin 25 itself, so no
  host JDK upgrade is needed. All referenced images publish `linux/arm64/v8`
  and `linux/amd64` manifests.

## Procedure (after the card gate is cleared)

1. Create and verify the machine:

   ```sh
   instabox create --name acciara-backend --template agent-browser \
     --meta purpose=acciora --meta env=isolated
   instabox get acciara-backend --json   # record id, vcpus, memMiB, maxRunMinutes
   instabox exec acciara-backend -- nproc \; free -h \; uname -m \; df -h /data
   ```

2. Prepare the machine (inspect first; install only what is missing):

   ```sh
   instabox exec acciara-backend -- docker --version \; docker compose version \; git --version
   instabox exec acciara-backend -- mkdir -p /data/acciora/redis-data /data/tmp
   ```

3. Push the validated source and configure secrets (machine-local `.env`, mode
   0600; isolated Neon branch direct JDBC endpoint; never production values):

   ```sh
   instabox push acciara-backend ./ /data/acciora/repo
   instabox exec acciara-backend --cwd /data/acciora/repo/deployment/instabox -- \
     cp .env.example .env   # then edit values on the machine, chmod 600 .env
   ```

   Deployment commit: the CI-green PR #1 head. Verify with
   `git -C /data/acciora/repo rev-parse HEAD` inside the machine.

4. Start the stack and publish the backend port (native InstaBox HTTPS URL;
   no Caddy, tunnel or custom domain):

   ```sh
   instabox exec acciara-backend --cwd /data/acciora/repo/deployment/instabox -- \
     docker compose up -d --build --wait
   instabox port publish acciara-backend 8080
   instabox port ls acciara-backend      # record the public HTTPS URL
   ```

5. Smoke-verify over the public URL: `/actuator/health`, `/docs`, login,
   CORS from the isolated frontend origin, one SSE tracking stream, and the
   ADMIN diagnostics endpoint (dependency RTTs, cgroup, timers). Redis must
   answer only inside the Compose network. For an authorized check, use
   `docker compose exec redis sh -c 'REDISCLI_AUTH="$REDIS_PASSWORD" redis-cli ping'`;
   no Redis port is published.

6. Isolated frontend: create a Vercel **preview** deployment with
   `VITE_API_BASE_URL=<public backend URL>` and matching
   `CORS_ALLOWED_ORIGINS`. Production Vercel settings are not changed. Run the
   Playwright workflows against the preview (admin only with an authorized
   token/credentials).

7. Workloads, in order, against the public URL (simulator run from a local
   machine; `--allow-remote` is required by the simulator for non-loopback):

   ```sh
   cd simulator
   PAYMENT_WEBHOOK_SECRET=<isolated secret> node run.js --scenario smoke \
     --base-url <public-url> --allow-remote --request-timeout-ms 120000
   PAYMENT_WEBHOOK_SECRET=<isolated secret> node run.js --scenario mandatory \
     --orders 50 --base-url <public-url> --allow-remote --request-timeout-ms 120000
   PAYMENT_WEBHOOK_SECRET=<isolated secret> npm run mandatory -- \
     --base-url <public-url> --allow-remote --request-timeout-ms 120000
   PAYMENT_WEBHOOK_SECRET=<isolated secret> npm run evaluation -- \
     --base-url <public-url> --allow-remote --request-timeout-ms 120000
   ```

   Collect per run: delivered/failed, duration, p50/p95/p99 by operation,
   missed heartbeats, HTTP errors, integrity counters,
   `instabox metrics acciara-backend --since 1h`, and before/after
   `/api/admin/diagnostics` (CPU throttling, memory, dependency RTTs, backlog).
   Acceptance: full delivery, zero integrity violations, zero missed mandatory
   heartbeats, and p95 within NFR targets (rider location 200 ms, offer
   retrieval/order retrieval 300 ms, creation/status/acceptance/webhook
   500 ms). The 206 ms rider-location p95 seen on the local 2-CPU quota is
   investigated only if reproduced here, with profiling first.

8. Lifecycle checks (genuine, no keep-alive tricks):
   - Idle pause: after 30 min without use the machine pauses; the first public
     URL request wakes it — measure that latency. (A manual `instabox suspend`
     does **not** wake from a URL; verify the 503 instead.)
   - Resume preserves processes (backend up without restart) and Redis AOF
     state; pending dispatch recovers from PostgreSQL/Redis after resume.
   - Max-run: first run allows 120 min, extending with use to at most 480 min;
     a max-run pause imposes a 5–20 min cooldown during which the URL cannot
     wake the machine. Document the observed limit from `instabox get`.
   - URL stability across pause/resume: the published URL is unchanged; after
     a stop/start the backend container restarts via `unless-stopped`.

## Historical cutover and rollback proposal (not current instructions)

- Cutover only after steps 5–8 pass in full: point the production frontend's
  API base at the InstaBox URL (or keep Render if lifecycle limits make the
  evaluator window unreliable), migrate workloads only — never run two
  dispatch workers against the same production data.
- Rollback: revert the frontend API base to Render, unpublish port 8080
  (`instabox port unpublish acciara-backend 8080`), and leave the machine
  paused. Render, Vercel production and Neon production are untouched by this
  candidate at every step. Deleting the machine is a separate owner decision.

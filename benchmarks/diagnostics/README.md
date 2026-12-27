# ACC-045 diagnostic evidence

Evidence in this directory is limited to sanitized, bounded observations. It is
not part of the 25-run campaign and must not be pooled with simulator reports.

- [Historical incident evidence](historical-incident-evidence.md) preserves the
  dated investigation and its limitations; it does not describe current state.
- `acciora-altare-smoke-bd833b0.json` records a four-order deployment smoke.
- `acciora-altare-mandatory-bd833b0-run1.json` retains the separate failed
  200-order Altare workload report; it is not a clean campaign acceptance run.
- `acciora-browser-smoke-bd833b0.json` records the one-order browser/API
  workflow. These reports include only the literal `<redacted>` webhook-secret
  placeholder in configuration metadata, not the signing secret.
- `manifests/acc045-runtime-reconnect-20261226.json` describes a no-workload
  sandbox-start and SSH reconnect observation.
- `results/acc045-runtime-after-reconnect-20261226.json` contains point-in-time
  process, readiness, and cgroup observations.
- `logs/acc045-ghcr-publish-20261226.txt` retains the relevant sanitized
  GitHub Actions failure evidence.
- `logs/acc045-ghcr-access-check-20261226.txt` records why the package's
  repository-level access settings could not be inspected.
- `logs/acc045-ghcr-package-presence-20261226.txt` records the authenticated
  GitHub UI result: the expected package is not currently visible in the
  owner's Packages page.
- `results/acc045-readonly-diagnostic-access-20261226.json` records HTTP
  responses from health and protected diagnostic endpoints; it contains no
  authorization headers or credentials.
- `results/acc045-heartbeat-correlation-20261226.json` contains coarse
  timestamp-matched heartbeat miss and application diagnostic snapshots from
  the retained 50-order reports and the already-existing sandbox log.
- `charts/` is intentionally empty: the available snapshots are not a
  continuous time series suitable for plotting.

The authenticated Redis status was not collected in this observation. An
unauthenticated `PING` returned `NOAUTH`; this is not a Redis availability
failure and is not treated as a successful health check.

# Benchmark results

Historical ACC-045 isolated-candidate evidence recorded on 2026-12-26:

- `acc045-smoke-10-20261226-1528.json` is a separate 10-order smoke, not part of the campaign. It delivered 10/10 with zero integrity violations.
- `acc045-50-run-1-20261226.json` delivered 50/50 with zero integrity violations and zero failed HTTP requests, but missed 30 strict heartbeat deadlines; it is failed and unaccepted.
- `acc045-50-run-2-20261226.manifest.json` records a failed scheduled slot: the SSH tunnel was down and no workload report was written.
- `acc045-50-run-3-20261226.json` delivered 50/50 with zero integrity violations and zero failed HTTP requests, but missed 23 strict heartbeat deadlines; it is failed and unaccepted.
- The remaining 22 planned campaign slots were not executed. After recovery and run 3, the sandbox stopped again; no more workload was started.
- The smoke infrastructure CSV contains 17 time-bounded diagnostic samples. No infrastructure CSV is available for the failed 50-order runs.

These are distinct from the later Altare production-targeted acceptance sequence. On 2026-12-27, its 100-order run failed with 71/100 delivered, 12,515 HTTP 502 responses, and 156 missed heartbeat deadlines. A separate Dec 26 200-order failure is documented in the [historical incident evidence](../diagnostics/historical-incident-evidence.md). Do not pool these deployments or workloads. The final 100-order report is not retained in this directory; do not infer a path or regenerate it from summary counts.

Do not place credentials, customer payloads, access tokens, payment signatures, or unredacted infrastructure logs here.

Future JSON files must include a unique run ID, simulator seed/configuration, explicit application version, cold/warm application state, timestamps, sanitized request observations, and the measured outcomes. Full infrastructure restarts must be recorded separately from application-process cold starts.

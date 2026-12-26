import { writeFileSync, mkdirSync } from "node:fs";
import { join, dirname } from "node:path";
import { fileURLToPath } from "node:url";
import { performance } from "node:perf_hooks";
import { latencySummary } from "./lib/metrics.js";

const root = dirname(fileURLToPath(import.meta.url));

/**
 * Isolated open-loop capacity experiment harness.
 * Strictly diagnostic: does NOT modify or replace mandatory scenario contracts.
 *
 * Usage:
 *   node capacity-bench.js --base-url http://localhost:8080 --rates 5,10,20,40,80,120
 *     --modes heartbeat,offers,mixed --duration-seconds 15 --riders 100
 *     [--admin-token <jwt>] [--report <path>]
 */
function parseArgs(argv) {
	const args = {
		baseUrl: "http://localhost:8080",
		rates: [5, 10, 20, 40, 80, 120],
		modes: ["heartbeat", "offers", "mixed"],
		durationSeconds: 15,
		riders: 100,
		maxInflight: 300,
		stopErrorRate: 0.05,
		stopP95Ms: 1500,
		requestTimeoutMs: 15000,
		nearLat: 21.1458,
		nearLng: 79.0882,
		adminToken: process.env.ADMIN_TOKEN ?? "",
		allowRemote: false,
		report: null
	};
	for (let i = 0; i < argv.length; i++) {
		const a = argv[i];
		if (!a.startsWith("--")) {
			throw new Error(`Unexpected arg: ${a}`);
		}
		const key = a.slice(2).replace(/-([a-z])/g, (_, c) => c.toUpperCase());
		if (key === "allowRemote") {
			args.allowRemote = true;
			continue;
		}
		const val = argv[++i];
		if (val === undefined) {
			throw new Error(`Missing value for ${a}`);
		}
		if (key === "rates") {
			args.rates = val.split(",").map(Number);
		} else if (key === "modes") {
			args.modes = val.split(",").map(s => s.trim());
		} else if (["durationSeconds", "riders", "maxInflight", "stopErrorRate", "stopP95Ms",
			"requestTimeoutMs", "nearLat", "nearLng"].includes(key)) {
			args[key] = Number(val);
		} else if (key in args) {
			args[key] = val;
		} else {
			throw new Error(`Unknown option: ${a}`);
		}
	}
	const url = new URL(args.baseUrl);
	const local = ["localhost", "127.0.0.1", "::1"].includes(url.hostname);
	if (!local && !args.allowRemote) {
		throw new Error("Remote targets require --allow-remote");
	}
	return args;
}

async function provisionRiders(args) {
	const t0 = performance.now();
	const res = await fetch(`${args.baseUrl.replace(/\/+$/, "")}/api/eval/actors`, {
		method: "POST",
		headers: { "Content-Type": "application/json" },
		body: JSON.stringify({
			riders: args.riders,
			restaurants: 0,
			customers: 0,
			rider_capacity: 2,
			near: { lat: args.nearLat, lng: args.nearLng }
		}),
		signal: AbortSignal.timeout(60000)
	});
	const elapsed = Math.round(performance.now() - t0);
	if (!res.ok) {
		throw new Error(`Provisioning failed: HTTP ${res.status}`);
	}
	const body = await res.json();
	const riders = body.riders ?? [];
	if (riders.length === 0) {
		throw new Error("No riders provisioned");
	}
	console.log(`Provisioned ${riders.length} riders in ${elapsed} ms`);
	return { riders, provisionMs: elapsed };
}

async function fetchDiagnostics(baseUrl, adminToken) {
	if (!adminToken) {
		return null;
	}
	try {
		const res = await fetch(`${baseUrl.replace(/\/+$/, "")}/api/admin/diagnostics`, {
			headers: { Authorization: `Bearer ${adminToken}` },
			signal: AbortSignal.timeout(5000)
		});
		if (!res.ok) {
			return { unavailable_http: res.status };
		}
		return await res.json();
	} catch (err) {
		return { unavailable_error: err.name };
	}
}

async function runStage({ baseUrl, riders, mode, rateRps, durationSeconds, maxInflight, requestTimeoutMs,
	nearLat, nearLng, adminToken }) {
	const beforeDiag = await fetchDiagnostics(baseUrl, adminToken);
	const base = baseUrl.replace(/\/+$/, "");
	const intervalMs = 1000 / rateRps;
	const totalPlanned = Math.max(1, Math.round(rateRps * durationSeconds));

	const latencies = [];
	const errors = {};
	let started = 0;
	let completed = 0;
	let dropped = 0;
	let inflight = 0;
	let maxObservedInflight = 0;
	const pending = new Set();

	const tStart = performance.now();
	for (let i = 0; i < totalPlanned; i++) {
		const due = tStart + i * intervalMs;
		const wait = due - performance.now();
		if (wait > 0) {
			await new Promise(resolve => setTimeout(resolve, wait));
		}
		if (inflight >= maxInflight) {
			dropped++;
			continue;
		}
		const rider = riders[i % riders.length];
		const isHeartbeat = mode === "heartbeat" || (mode === "mixed" && i % 6 === 0);
		started++;
		inflight++;
		maxObservedInflight = Math.max(maxObservedInflight, inflight);

		const p = (async () => {
			const r0 = performance.now();
			let outcome = "network";
			try {
				const res = isHeartbeat
					? await fetch(`${base}/api/riders/${rider.id}/location`, {
						method: "POST",
						headers: {
							"Content-Type": "application/json",
							Authorization: `Bearer ${rider.token}`
						},
						body: JSON.stringify({
							lat: nearLat + ((i % 10) - 5) * 0.0005,
							lng: nearLng + ((i % 7) - 3) * 0.0005
						}),
						signal: AbortSignal.timeout(requestTimeoutMs)
					})
					: await fetch(`${base}/api/riders/${rider.id}/offers`, {
						method: "GET",
						headers: { Authorization: `Bearer ${rider.token}` },
						signal: AbortSignal.timeout(requestTimeoutMs)
					});
				outcome = res.status;
				await res.text();
			} catch (err) {
				outcome = err.name === "TimeoutError" ? "timeout" : "network";
			} finally {
				const dt = performance.now() - r0;
				latencies.push(dt);
				if (outcome !== 200 && outcome !== 201) {
					const k = String(outcome);
					errors[k] = (errors[k] ?? 0) + 1;
				}
				completed++;
				inflight--;
			}
		})();
		pending.add(p);
		p.finally(() => pending.delete(p));
	}
	await Promise.allSettled([...pending]);
	const elapsedSec = (performance.now() - tStart) / 1000;
	const afterDiag = await fetchDiagnostics(baseUrl, adminToken);

	const summary = latencySummary(latencies);
	const errorCount = Object.values(errors).reduce((a, b) => a + b, 0);
	const errorRate = completed === 0 ? 1 : errorCount / completed;

	return {
		mode,
		offered_rps: rateRps,
		planned: totalPlanned,
		started,
		completed,
		dropped_overload: dropped,
		elapsed_seconds: Math.round(elapsedSec * 100) / 100,
		completed_rps: Math.round((completed / elapsedSec) * 100) / 100,
		max_inflight: maxObservedInflight,
		error_count: errorCount,
		error_rate: Math.round(errorRate * 10000) / 10000,
		errors,
		latency_ms: summary,
		diagnostics_before: beforeDiag,
		diagnostics_after: afterDiag
	};
}

async function main() {
	const args = parseArgs(process.argv.slice(2));
	const { riders, provisionMs } = await provisionRiders(args);
	// No location pre-warmup: each stage reports the state produced by earlier stages.
	const results = [];
	for (const mode of args.modes) {
		console.log(`\n=== Mode: ${mode} ===`);
		for (const rate of args.rates) {
			const stage = await runStage({ ...args, riders, mode, rateRps: rate });
			results.push(stage);
			const diag = stage.diagnostics_after;
			const cpu = diag?.jvm?.process_cpu_usage != null ? `${(diag.jvm.process_cpu_usage * 100).toFixed(1)}%` : "n/a";
			const throttled = diag?.cgroup?.cpu_throttled_periods ?? "n/a";
			console.log(
				`rate=${rate} rps | completed=${stage.completed_rps} rps | dropped=${stage.dropped_overload} | ` +
				`p50=${stage.latency_ms.p50}ms p95=${stage.latency_ms.p95}ms p99=${stage.latency_ms.p99}ms | ` +
				`err=${(stage.error_rate * 100).toFixed(2)}% | maxInflight=${stage.max_inflight} | cpu=${cpu} throttled=${throttled}`
			);
			if (stage.error_rate > args.stopErrorRate || stage.latency_ms.p95 > args.stopP95Ms
				|| stage.dropped_overload > 0) {
				console.log(`Saturation reached for mode=${mode} at ${rate} rps; stopping escalation.`);
				break;
			}
			await new Promise(resolve => setTimeout(resolve, 1500));
		}
	}

	const report = {
		captured_at: new Date().toISOString(),
		base_url: args.baseUrl,
		provision_ms: provisionMs,
		riders: args.riders,
		duration_seconds: args.durationSeconds,
		results
	};
	const outPath = args.report ?? join(root, "reports", `capacity-${new Date().toISOString().replaceAll(":", "-")}.json`);
	mkdirSync(dirname(outPath), { recursive: true });
	writeFileSync(outPath, JSON.stringify(report, null, 2));
	console.log(`\nSaved capacity report: ${outPath}`);
}

main().catch(err => {
	console.error(err);
	process.exit(1);
});

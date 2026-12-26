import { mkdirSync, writeFileSync } from "node:fs";
import { dirname } from "node:path";
import { ApiClient } from "./lib/api.js";
import { provisionActors } from "./lib/actors.js";
import { loadConfig } from "./lib/config.js";
import { Metrics } from "./lib/metrics.js";
import { Simulation } from "./lib/workflow.js";

const config = loadConfig(process.argv.slice(2));
const metrics = new Metrics();
const api = new ApiClient({ baseUrl: config.baseUrl, metrics, timeoutMs: config.requestTimeoutMs });

console.log(`Acciora simulator: scenario=${config.scenario} target=${config.baseUrl}`);
console.log(`Expected actors: riders=${config.riders} restaurants=${config.restaurants} customers=${config.customers}`);
console.log(`Expected orders: ${config.orders} at ${config.arrivalRate}/s, riders capacity ${config.riderCapacity}`);

try {
	const startedAt = new Date();
	const actors = await provisionActors(api, config);
	const report = await new Simulation({ api, config, actors, metrics, startedAt }).run();
	mkdirSync(dirname(config.report), { recursive: true });
	writeFileSync(config.report, JSON.stringify(report, null, 2));
	printSummary(report, config.report);
	process.exitCode = report.passed ? 0 : 1;
}
catch (error) {
	console.error(`Simulator failed: ${error.message}`);
	process.exitCode = 2;
}

function printSummary(report, reportPath) {
	const orders = report.orders;
	console.log("");
	console.log(`Orders submitted=${orders.submitted} created=${orders.created} paid=${orders.paid} `
		+ `accepted=${orders.accepted} ready=${orders.ready} assigned=${orders.assigned} `
		+ `picked_up=${orders.picked_up} delivered=${orders.delivered}`);
	console.log(`Offers observed=${report.offers.observed} accepted=${report.offers.accepted} `
		+ `rejected=${report.offers.rejected} ignored=${report.offers.ignored}`);
	console.log(`Workload: submission_window=${report.workload.submission_window_seconds}s `
		+ `peak_backlog=${report.workload.peak_backlog} final_backlog=${report.workload.final_backlog} `
		+ `peak_active=${report.workload.peak_active_assignments}/${report.workload.total_rider_capacity}`);
	console.log(`Integrity: ${JSON.stringify(report.integrity)}`);
	console.log(`HTTP failures: ${report.failures.length === 0 ? "none" : JSON.stringify(report.failures)}`);
	for (const [operation, latency] of Object.entries(report.latency_ms)) {
		console.log(`  ${operation.padEnd(16)} n=${String(latency.count).padEnd(5)} p50=${latency.p50}ms `
			+ `p95=${latency.p95}ms p99=${latency.p99}ms max=${latency.max}ms`);
	}
	console.log("");
	console.log(`Report: ${reportPath}`);
	console.log(`Result: ${report.passed ? "PASSED" : "FAILED"} (${report.pass_criteria})`);
	if (!report.passed) {
		console.log("The report contains unfinished or failed work; nothing was retried or fabricated.");
	}
}

import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { dirname, join } from "node:path";

const root = dirname(dirname(fileURLToPath(import.meta.url)));

export const defaults = {
	baseUrl: "http://localhost:8080",
	scenario: "smoke",
	nearLat: 21.1458,
	nearLng: 79.0882,
	riders: null,
	restaurants: null,
	customers: null,
	orders: null,
	riderCapacity: null,
	arrivalRate: null,
	timeoutSeconds: null,
	requestTimeoutMs: 20000,
	actorRequestTimeoutMs: null,
	locationIntervalMs: 5000,
	pollIntervalMs: 1000,
	readyPollIntervalMs: 300,
	prepDelayMs: 1500,
	submitConcurrency: 32,
	heartbeatConcurrency: 32,
	pollConcurrency: 32,
	readyConcurrency: 16,
	staggerHeartbeats: false,
	strictDeadlines: true,
	seed: 42,
	ignoreOfferRatio: 0,
	offlineRiderRatio: 0,
	completeDeliveries: true,
	webhookSecret: process.env.PAYMENT_WEBHOOK_SECRET ?? "",
	report: null,
	allowRemote: false,
	quiet: false,
	startupState: "unspecified",
	appVersion: process.env.ACCIORA_APP_VERSION ?? "NOT_PROVIDED",
	benchmarkRunId: null
};

const numeric = new Set(["riders", "restaurants", "customers", "orders", "riderCapacity", "arrivalRate",
	"timeoutSeconds", "requestTimeoutMs", "actorRequestTimeoutMs", "locationIntervalMs", "pollIntervalMs", "readyPollIntervalMs",
	"prepDelayMs", "submitConcurrency", "heartbeatConcurrency", "pollConcurrency", "readyConcurrency",
	"seed", "ignoreOfferRatio", "offlineRiderRatio", "nearLat", "nearLng"]);
const boolean = new Set(["completeDeliveries", "allowRemote", "quiet", "staggerHeartbeats", "strictDeadlines"]);

/** Parses `--key value` / `--flag` pairs and merges a scenario preset with explicit overrides. */
export function loadConfig(argv) {
	const scenarios = JSON.parse(readFileSync(join(root, "config", "scenarios.json"), "utf8"));
	const overrides = {};
	for (let index = 0; index < argv.length; index++) {
		const argument = argv[index];
		if (!argument.startsWith("--")) {
			throw new Error(`Unexpected argument: ${argument}`);
		}
		const key = argument.slice(2).replace(/-([a-z])/g, (_, letter) => letter.toUpperCase());
		if (!(key in defaults)) {
			throw new Error(`Unknown option: ${argument}`);
		}
		if (boolean.has(key)) {
			overrides[key] = true;
		} else {
			const value = argv[++index];
			if (value === undefined) {
				throw new Error(`Missing value for ${argument}`);
			}
			overrides[key] = numeric.has(key) ? Number(value) : value;
		}
	}
	const scenario = overrides.scenario ?? defaults.scenario;
	if (!scenarios[scenario]) {
		throw new Error(`Unknown scenario "${scenario}". Available: ${Object.keys(scenarios).join(", ")}`);
	}
	const config = { ...defaults, ...scenarios[scenario], ...overrides, scenario };
	config.actorRequestTimeoutMs ??= config.requestTimeoutMs;
	validate(config);
	return config;
}

function validate(config) {
	for (const key of ["riders", "restaurants", "customers", "orders"]) {
		if (!Number.isInteger(config[key]) || config[key] < 0) {
			throw new Error(`--${kebab(key)} must be a non-negative integer`);
		}
	}
	if (config.riders + config.restaurants + config.customers > 1000) {
		throw new Error("The evaluation endpoint accepts at most 1000 actors per request");
	}
	if (!Number.isInteger(config.riderCapacity) || config.riderCapacity < 1) {
		throw new Error("--rider-capacity must be a positive integer");
	}
	if (!(config.nearLat >= -90 && config.nearLat <= 90) || !(config.nearLng >= -180 && config.nearLng <= 180)) {
		throw new Error("--near-lat/--near-lng must be valid coordinates");
	}
	if (!(config.arrivalRate > 0)) {
		throw new Error("--arrival-rate must be positive");
	}
	if (!(config.timeoutSeconds > 0)) {
		throw new Error("--timeout-seconds must be positive");
	}
	if (!(config.requestTimeoutMs > 0)) {
		throw new Error("--request-timeout-ms must be positive");
	}
	if (!(config.actorRequestTimeoutMs > 0)) {
		throw new Error("--actor-request-timeout-ms must be positive");
	}
	if (config.ignoreOfferRatio < 0 || config.ignoreOfferRatio > 1) {
		throw new Error("--ignore-offer-ratio must be between 0 and 1");
	}
	if (config.offlineRiderRatio < 0 || config.offlineRiderRatio > 1) {
		throw new Error("--offline-rider-ratio must be between 0 and 1");
	}
	if (!["cold", "warm", "unspecified"].includes(config.startupState)) {
		throw new Error("--startup-state must be cold, warm, or unspecified");
	}
	const url = new URL(config.baseUrl);
	const local = ["localhost", "127.0.0.1", "::1"].includes(url.hostname);
	if (!local && !config.allowRemote) {
		throw new Error("Remote targets require --allow-remote; never point load testing at unrelated services");
	}
	if (!config.webhookSecret) {
		throw new Error("PAYMENT_WEBHOOK_SECRET (or --webhook-secret) is required to sign payment events");
	}
	if (config.report === null) {
		config.report = join(root, "reports", `${config.scenario}-${new Date().toISOString().replaceAll(":", "-")}.json`);
	}
}

function kebab(value) {
	return value.replace(/[A-Z]/g, letter => `-${letter.toLowerCase()}`);
}

export { root };

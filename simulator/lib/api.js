export class ApiError extends Error {

	constructor(operation, status, body) {
		super(`${operation} failed with HTTP ${status}`);
		this.name = "ApiError";
		this.operation = operation;
		this.status = status;
		this.body = body;
	}

	code() {
		return this.body?.code ?? null;
	}
}

/** Thin fetch wrapper that records every request's latency and outcome. */
export class ApiClient {

	constructor({ baseUrl, metrics, timeoutMs = 20000 }) {
		this.baseUrl = baseUrl.replace(/\/+$/, "");
		this.metrics = metrics;
		this.timeoutMs = timeoutMs;
	}

	get(operation, path, options = {}) {
		return this.request(operation, "GET", path, options);
	}

	post(operation, path, options = {}) {
		return this.request(operation, "POST", path, options);
	}

	async request(operation, method, path, { token, body, rawBody, headers = {}, timeoutMs = this.timeoutMs } = {}) {
		const started = performance.now();
		let outcome = "network";
		try {
			const response = await fetch(this.baseUrl + path, {
				method,
				headers: {
					...(body !== undefined || rawBody !== undefined ? { "Content-Type": "application/json" } : {}),
					...(token ? { Authorization: `Bearer ${token}` } : {}),
					...headers
				},
				body: rawBody ?? (body === undefined ? undefined : JSON.stringify(body)),
				signal: AbortSignal.timeout(timeoutMs)
			});
			outcome = response.status;
			const text = await response.text();
			let parsed = null;
			if (text) {
				try {
					parsed = JSON.parse(text);
				}
				catch {
					parsed = text;
				}
			}
			if (!response.ok) {
				throw new ApiError(operation, response.status, parsed);
			}
			return { status: response.status, body: parsed };
		}
		finally {
			this.metrics.record(operation, performance.now() - started, outcome);
		}
	}
}

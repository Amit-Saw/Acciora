export function sleep(milliseconds) {
	return new Promise(resolve => setTimeout(resolve, milliseconds));
}

/** Deterministic PRNG so scenarios are reproducible from a seed. */
export function seededRandom(seed) {
	let state = seed >>> 0;
	return () => {
		state = (state + 0x6d2b79f5) >>> 0;
		let value = state;
		value = Math.imul(value ^ (value >>> 15), value | 1);
		value ^= value + Math.imul(value ^ (value >>> 7), value | 61);
		return ((value ^ (value >>> 14)) >>> 0) / 4294967296;
	};
}

/** Bounds how many independent operations run at the same time. */
export function limiter(maximum) {
	let active = 0;
	let maxActive = 0;
	let maxQueued = 0;
	const queue = [];
	const next = () => {
		if (active >= maximum || queue.length === 0) {
			return;
		}
		active++;
		if (active > maxActive) {
			maxActive = active;
		}
		const { task, resolve, reject } = queue.shift();
		Promise.resolve().then(task).then(resolve, reject).finally(() => {
			active--;
			next();
		});
	};
	const run = task => new Promise((resolve, reject) => {
		queue.push({ task, resolve, reject });
		if (queue.length > maxQueued) {
			maxQueued = queue.length;
		}
		next();
	});
	run.stats = () => ({ active, queued: queue.length, maxActive, maxQueued });
	return run;
}

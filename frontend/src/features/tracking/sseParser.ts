export interface SseEvent {
	id: string | null;
	event: string;
	data: string;
}

/** Incremental Server-Sent Events parser (text/event-stream). */
export class SseParser {

	private buffer = "";

	feed(chunk: string): SseEvent[] {
		// Normalize CRLF and lone CR line endings, keeping a trailing CR for the
		// next chunk so a split \r\n pair cannot create a false event boundary.
		const combined = this.buffer + chunk;
		this.buffer = combined.replace(/\r\n/g, "\n").replace(/\r(?!$)/g, "\n");
		const events: SseEvent[] = [];
		let boundary = this.buffer.indexOf("\n\n");
		while (boundary >= 0) {
			const block = this.buffer.slice(0, boundary);
			this.buffer = this.buffer.slice(boundary + 2);
			const event = parseBlock(block);
			if (event !== null) {
				events.push(event);
			}
			boundary = this.buffer.indexOf("\n\n");
		}
		return events;
	}
}

function parseBlock(block: string): SseEvent | null {
	let id: string | null = null;
	let event = "message";
	const data: string[] = [];
	for (const line of block.split("\n")) {
		if (line === "" || line.startsWith(":")) {
			continue;
		}
		const colon = line.indexOf(":");
		const field = colon === -1 ? line : line.slice(0, colon);
		let value = colon === -1 ? "" : line.slice(colon + 1);
		if (value.startsWith(" ")) {
			value = value.slice(1);
		}
		if (field === "id") {
			id = value;
		}
		else if (field === "event") {
			event = value;
		}
		else if (field === "data") {
			data.push(value);
		}
	}
	return data.length === 0 ? null : { id, event, data: data.join("\n") };
}

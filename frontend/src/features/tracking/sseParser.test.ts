import { describe, expect, it } from "vitest";
import { SseParser } from "./sseParser";

describe("SseParser", () => {
	it("parses id, event and data fields", () => {
		const parser = new SseParser();
		expect(parser.feed("id: 7\nevent: rider_location\ndata: {\"lat\":1}\n\n")).toEqual([
			{ id: "7", event: "rider_location", data: "{\"lat\":1}" }
		]);
	});

	it("joins multi-line data with newlines and ignores comments", () => {
		const parser = new SseParser();
		expect(parser.feed(": keep-alive\nevent: note\ndata: first\ndata: second\n\n")).toEqual([
			{ id: null, event: "note", data: "first\nsecond" }
		]);
	});

	it("handles events split across arbitrary chunks", () => {
		const parser = new SseParser();
		expect(parser.feed("event: snap")).toEqual([]);
		expect(parser.feed("shot\ndata: {")).toEqual([]);
		expect(parser.feed("\"a\":1}\n")).toEqual([]);
		expect(parser.feed("\n")).toEqual([{ id: null, event: "snapshot", data: "{\"a\":1}" }]);
	});

	it("normalizes CRLF, including a pair split between chunks", () => {
		const parser = new SseParser();
		expect(parser.feed("event: a\r")).toEqual([]);
		expect(parser.feed("\ndata: 1\r\n\r\n")).toEqual([{ id: null, event: "a", data: "1" }]);
	});

	it("ignores blocks without data and defaults the event name", () => {
		const parser = new SseParser();
		expect(parser.feed("event: empty\n\n")).toEqual([]);
		expect(parser.feed("data: plain\n\n")).toEqual([{ id: null, event: "message", data: "plain" }]);
	});
});

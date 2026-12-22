import { useState } from "react";
import { ApiError } from "../../shared/api/client";
import { Button, Card, Field } from "../../shared/components/ui";
import { askSupport } from "./supportApi";
import type { SupportAnswer } from "./supportApi";

interface Entry {
	id: string;
	question: string;
	response?: SupportAnswer;
	failure?: string;
}

const CUSTOMER_SUGGESTIONS = ["Where is my order?", "Why is my order delayed?",
	"Has a rider been assigned?", "What is my estimated delivery time?", "Is my payment confirmed?"];

const ADMIN_SUGGESTIONS = ["Which orders are delayed?", "Why are orders waiting for riders?",
	"Which riders are offline?", "What is causing dispatch backlog?"];

const MAX_HISTORY = 5;

const SOURCE_LABEL: Record<string, { text: string; fallback: boolean }> = {
	AI_TOOL_CALLING: { text: "AI answer · grounded in backend tools", fallback: false },
	DETERMINISTIC_FALLBACK: { text: "Deterministic fallback · AI unavailable", fallback: true },
	CLARIFICATION_REQUIRED: { text: "Clarification needed", fallback: false }
};

/**
 * Shared conversational support for customers and administrators. Answers are
 * rendered as plain text; the browser never adds operational conclusions.
 */
export function SupportPanel({ variant }: { variant: "customer" | "admin" }) {
	const suggestions = variant === "admin" ? ADMIN_SUGGESTIONS : CUSTOMER_SUGGESTIONS;
	const [entries, setEntries] = useState<Entry[]>([]);
	const [question, setQuestion] = useState("");
	const [orderId, setOrderId] = useState("");
	const [pending, setPending] = useState(false);

	const ask = async (text: string) => {
		const trimmed = text.trim();
		if (pending || trimmed === "") {
			return;
		}
		const entry: Entry = { id: crypto.randomUUID(), question: trimmed };
		setEntries(current => [...current.slice(-(MAX_HISTORY - 1)), entry]);
		setPending(true);
		try {
			const response = await askSupport(trimmed, orderId.trim() || undefined);
			setEntries(current => current.map(item => item.id === entry.id ? { ...item, response } : item));
			setQuestion("");
		}
		catch (error) {
			const failure = error instanceof ApiError && error.status === 404
				? "That order could not be found or is not accessible to your account."
				: error instanceof ApiError && error.status === 503
					? "AI support is temporarily unavailable. Your question was kept; you can retry."
					: error instanceof ApiError ? error.message : "Unable to reach support. Please try again.";
			setEntries(current => current.map(item => item.id === entry.id ? { ...item, failure } : item));
		}
		finally {
			setPending(false);
		}
	};

	return <div className="space-y-5">
		<header>
			<h1 className="text-2xl font-semibold">{variant === "admin" ? "Operational AI support" : "AI support"}</h1>
			<p className="text-sm text-muted">
				{variant === "admin"
					? "Questions are answered only through authorized, read-only backend tools."
					: "Ask about your orders. Answers use your authorized order data."}
			</p>
		</header>
		<Card title="Suggested questions">
			<div className="flex flex-wrap gap-2">{suggestions.map(suggestion =>
				<Button key={suggestion} variant="secondary" disabled={pending}
					onClick={() => { void ask(suggestion); }}>{suggestion}</Button>)}</div>
		</Card>
		<Card title="Ask a question">
			<form className="space-y-3" onSubmit={event => { event.preventDefault(); void ask(question); }}>
				<Field id="support-order" label={variant === "admin" ? "Order ID (optional)" : "Order ID (optional for order questions)"}
					value={orderId} onChange={event => setOrderId(event.target.value)} />
				<Field id="support-question" label="Your question" value={question} maxLength={2000}
					onChange={event => setQuestion(event.target.value)} />
				<Button type="submit" disabled={pending}>{pending ? "Asking…" : "Send question"}</Button>
			</form>
		</Card>
		<section aria-label="Conversation" className="space-y-4">
			{entries.length === 0 && <p className="text-sm text-muted">No questions yet.</p>}
			{entries.map(entry => <article key={entry.id} className="space-y-2 rounded-xl border border-border bg-surface p-4">
				<h2 className="text-sm font-medium">You asked: {entry.question}</h2>
				{entry.failure && <p role="alert" className="text-sm text-danger">{entry.failure}</p>}
				{entry.response && <AnswerView answer={entry.response} />}
			</article>)}
		</section>
	</div>;
}

function AnswerView({ answer }: { answer: SupportAnswer }) {
	const source = SOURCE_LABEL[answer.source] ?? { text: `AI answer (${answer.source})`, fallback: false };
	return <div className="space-y-3 text-sm">
		<p className={`inline-block rounded-full px-3 py-1 text-xs ${source.fallback
			? "bg-elevated text-warning" : "bg-elevated text-accent"}`}>{source.text}</p>
		<p className="whitespace-pre-wrap">{answer.answer}</p>
		{answer.facts && <dl className="grid grid-cols-2 gap-1 text-xs text-muted">
			{answer.facts.order_status && <><dt>Order status</dt><dd>{answer.facts.order_status}</dd></>}
			{answer.facts.payment_status && <><dt>Payment</dt><dd>{answer.facts.payment_status}</dd></>}
			{answer.facts.dispatch_status && <><dt>Dispatch</dt><dd>{answer.facts.dispatch_status}</dd></>}
			{answer.facts.eta_minutes !== null && <><dt>ETA</dt><dd>{answer.facts.eta_minutes} minutes</dd></>}
			{answer.facts.rider_online !== null && <><dt>Rider online</dt>
				<dd>{answer.facts.rider_online ? "Yes" : "No"}</dd></>}
		</dl>}
		{answer.delay && <p className="text-xs text-muted">
			Delay: {answer.delay.is_delayed ? answer.delay.primary_reason : "none"}
			{answer.delay.secondary_reasons.length > 0 && ` (+ ${answer.delay.secondary_reasons.join(", ")})`}
			{" · "}evaluated {new Date(answer.delay.evaluated_at).toLocaleString()}
		</p>}
		{answer.tools_used.length > 0 && <p className="text-xs text-muted">Tools used: {answer.tools_used.join(", ")}</p>}
		<p className="text-xs text-muted">Generated {new Date(answer.generated_at).toLocaleString()}</p>
	</div>;
}

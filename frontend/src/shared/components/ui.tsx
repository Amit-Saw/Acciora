import type { ButtonHTMLAttributes, InputHTMLAttributes, ReactNode } from "react";

type Variant = "primary" | "secondary" | "danger";

const VARIANTS: Record<Variant, string> = {
	primary: "bg-accent text-background hover:bg-accent-hover",
	secondary: "bg-elevated text-ink border border-border hover:border-accent",
	danger: "bg-danger text-background hover:opacity-90"
};

export function Button({ variant = "primary", className = "", ...props }:
	ButtonHTMLAttributes<HTMLButtonElement> & { variant?: Variant }) {
	return (
		<button
			className={`inline-flex items-center justify-center gap-2 rounded-lg px-4 py-2 text-sm font-medium transition disabled:cursor-not-allowed disabled:opacity-50 ${VARIANTS[variant]} ${className}`}
			{...props}
		/>
	);
}

export function Field({ label, error, id, ...props }:
	InputHTMLAttributes<HTMLInputElement> & { label: string; error?: string }) {
	const errorId = `${id}-error`;
	return (
		<div className="flex flex-col gap-1.5">
			<label htmlFor={id} className="text-sm font-medium text-ink">{label}</label>
			<input
				id={id}
				aria-invalid={error !== undefined}
				aria-describedby={error ? errorId : undefined}
				className="rounded-lg border border-border bg-surface px-3 py-2 text-sm text-ink outline-none focus:border-accent"
				{...props}
			/>
			{error && <p id={errorId} role="alert" className="text-xs text-danger">{error}</p>}
		</div>
	);
}

export function Card({ title, children, className = "" }:
	{ title?: string; children: ReactNode; className?: string }) {
	return (
		<section className={`rounded-xl border border-border bg-surface p-5 ${className}`}>
			{title && <h2 className="mb-3 text-base font-semibold text-ink">{title}</h2>}
			{children}
		</section>
	);
}

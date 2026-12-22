import { useState } from "react";
import type { FormEvent } from "react";
import { useNavigate } from "react-router-dom";
import { ApiError } from "../../../shared/api/client";
import { Button, Field } from "../../../shared/components/ui";
import { registerRequest } from "../authApi";

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export function RegisterPage() {
	const navigate = useNavigate();
	const [displayName, setDisplayName] = useState("");
	const [email, setEmail] = useState("");
	const [password, setPassword] = useState("");
	const [errors, setErrors] = useState<{ displayName?: string; email?: string; password?: string }>({});
	const [formError, setFormError] = useState<string | null>(null);
	const [submitting, setSubmitting] = useState(false);

	const submit = async (event: FormEvent<HTMLFormElement>) => {
		event.preventDefault();
		if (submitting) {
			return;
		}
		const nextErrors: typeof errors = {};
		if (displayName.trim().length < 2) {
			nextErrors.displayName = "Display name must be at least 2 characters.";
		}
		if (!EMAIL_PATTERN.test(email.trim())) {
			nextErrors.email = "Enter a valid email address.";
		}
		if (password.length < 12) {
			nextErrors.password = "Password must be at least 12 characters.";
		}
		setErrors(nextErrors);
		setFormError(null);
		if (Object.keys(nextErrors).length > 0) {
			return;
		}
		setSubmitting(true);
		try {
			await registerRequest({ email: email.trim(), password, displayName: displayName.trim() });
			navigate("/login", { replace: true, state: { registered: true } });
		}
		catch (error) {
			setFormError(error instanceof ApiError && error.status === 409
				? "An account with this email already exists."
				: "Unable to create the account. Please try again.");
		}
		finally {
			setSubmitting(false);
		}
	};

	return (
		<div className="flex min-h-full items-center justify-center bg-background p-4">
			<form onSubmit={submit} noValidate
				className="flex w-full max-w-sm flex-col gap-4 rounded-xl border border-border bg-surface p-6">
				<div>
					<h1 className="text-xl font-semibold">Create a customer account</h1>
					<p className="text-sm text-muted">Public registration is limited to customers.</p>
				</div>
				{formError && <p role="alert" className="rounded-lg bg-elevated p-3 text-sm text-danger">{formError}</p>}
				<Field id="display-name" label="Display name" value={displayName}
					error={errors.displayName} onChange={event => setDisplayName(event.target.value)} />
				<Field id="email" label="Email" type="email" autoComplete="email" value={email}
					error={errors.email} onChange={event => setEmail(event.target.value)} />
				<Field id="password" label="Password" type="password" autoComplete="new-password"
					value={password} error={errors.password}
					onChange={event => setPassword(event.target.value)} />
				<Button type="submit" disabled={submitting}>
					{submitting ? "Creating account..." : "Create account"}
				</Button>
				<Button type="button" variant="secondary" onClick={() => navigate("/login")}>
					Back to sign in
				</Button>
			</form>
		</div>
	);
}

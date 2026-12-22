import { useState } from "react";
import type { FormEvent } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { ApiError } from "../../../shared/api/client";
import { Button, Field } from "../../../shared/components/ui";
import { useAuth } from "../AuthContext";
import { ROLE_HOME } from "../roles";

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

function isRoleDestination(path: string, role: string, roleHome: Record<string, string>): boolean {
	const home = roleHome[role];
	return home !== undefined && (path === home || path.startsWith(`${home}/`));
}

export function LoginPage() {
	const { login } = useAuth();
	const navigate = useNavigate();
	const location = useLocation();
	const [email, setEmail] = useState("");
	const [password, setPassword] = useState("");
	const [errors, setErrors] = useState<{ email?: string; password?: string }>({});
	const [formError, setFormError] = useState<string | null>(null);
	const [submitting, setSubmitting] = useState(false);
	const registered = (location.state as { registered?: boolean } | null)?.registered === true;

	const submit = async (event: FormEvent<HTMLFormElement>) => {
		event.preventDefault();
		if (submitting) {
			return;
		}
		const nextErrors: { email?: string; password?: string } = {};
		if (email.trim() === "") {
			nextErrors.email = "Email is required.";
		}
		else if (!EMAIL_PATTERN.test(email.trim())) {
			nextErrors.email = "Enter a valid email address.";
		}
		if (password === "") {
			nextErrors.password = "Password is required.";
		}
		setErrors(nextErrors);
		setFormError(null);
		if (Object.keys(nextErrors).length > 0) {
			return;
		}
		setSubmitting(true);
		try {
			const role = await login(email.trim(), password);
			const from = (location.state as { from?: string } | null)?.from;
			// A saved destination belongs to a prior identity; follow it only when
			// it is valid for the role the backend just issued.
			navigate(from && isRoleDestination(from, role, ROLE_HOME) ? from : ROLE_HOME[role],
				{ replace: true });
		}
		catch (error) {
			setFormError(error instanceof ApiError && error.status === 401
				? "Email or password is incorrect."
				: "Unable to sign in. Please try again.");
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
					<h1 className="text-xl font-semibold">Sign in to Acciora</h1>
					<p className="text-sm text-muted">Use your account credentials.</p>
				</div>
				{registered && <p className="text-sm text-success" role="status">Account created. Sign in to continue.</p>}
				{formError && <p role="alert" className="rounded-lg bg-elevated p-3 text-sm text-danger">{formError}</p>}
				<Field id="email" label="Email" type="email" autoComplete="email" value={email}
					error={errors.email} onChange={event => setEmail(event.target.value)} />
				<Field id="password" label="Password" type="password" autoComplete="current-password"
					value={password} error={errors.password}
					onChange={event => setPassword(event.target.value)} />
				<Button type="submit" disabled={submitting}>
					{submitting ? "Signing in..." : "Sign in"}
				</Button>
				<Button type="button" variant="secondary" onClick={() => navigate("/register")}>
					Create a customer account
				</Button>
			</form>
		</div>
	);
}

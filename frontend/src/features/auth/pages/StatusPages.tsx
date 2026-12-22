import { Link } from "react-router-dom";

export function UnauthorizedPage() {
	return (
		<div className="flex min-h-full flex-col items-center justify-center gap-3 bg-background p-4 text-center">
			<h1 className="text-2xl font-semibold">Insufficient permission</h1>
			<p className="text-sm text-muted">Your account does not have access to this area.</p>
			<Link to="/" className="text-sm font-medium text-accent underline">Return to the application</Link>
		</div>
	);
}

export function NotFoundPage() {
	return (
		<div className="flex min-h-full flex-col items-center justify-center gap-3 bg-background p-4 text-center">
			<h1 className="text-2xl font-semibold">Page not found</h1>
			<p className="text-sm text-muted">The requested page does not exist.</p>
			<Link to="/" className="text-sm font-medium text-accent underline">Return to the application</Link>
		</div>
	);
}

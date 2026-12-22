import { ApiError } from "../api/client";
import { Button } from "./ui";

export function errorMessage(error: unknown): string {
	if (error instanceof ApiError) {
		if (error.status === 403) return "You do not have permission to access this resource.";
		if (error.status === 404) return "The requested resource could not be found.";
		return error.message;
	}
	return "Unable to reach the service. Please try again.";
}

export function QueryFeedback({ pending, error, retry }: {
	pending: boolean; error: unknown; retry: () => void;
}) {
	if (pending) return <p role="status" className="py-6 text-sm text-muted">Loading…</p>;
	if (error) return <div role="alert" className="flex flex-col items-start gap-3 py-4">
		<p className="text-sm text-danger">{errorMessage(error)}</p>
		<Button variant="secondary" onClick={retry}>Try again</Button>
	</div>;
	return null;
}

export function Pagination({ page, pages, total, pending, onPage }: {
	page: number; pages: number; total: number; pending: boolean; onPage: (page: number) => void;
}) {
	return <nav aria-label="Pagination" className="flex flex-wrap items-center gap-3 text-sm">
		<span className="text-muted">{total} results · Page {page + 1} of {Math.max(1, pages)}</span>
		<Button variant="secondary" aria-label="Previous page" disabled={pending || page === 0}
			onClick={() => onPage(page - 1)}>Previous</Button>
		<Button variant="secondary" aria-label="Next page" disabled={pending || page + 1 >= pages}
			onClick={() => onPage(page + 1)}>Next</Button>
	</nav>;
}

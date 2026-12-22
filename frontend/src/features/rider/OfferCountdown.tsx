import { useEffect, useState } from "react";

/** Counts down from the server-provided expiration instant, not from first render. */
export function OfferCountdown({ expiresAt }: { expiresAt: string }) {
	const [now, setNow] = useState(() => Date.now());
	useEffect(() => {
		const timer = setInterval(() => setNow(Date.now()), 1_000);
		return () => clearInterval(timer);
	}, []);
	const seconds = Math.max(0, Math.ceil((new Date(expiresAt).getTime() - now) / 1_000));
	return <span role="timer" aria-label="Offer time remaining" className={seconds <= 5 ? "text-danger" : "text-muted"}>
		{seconds === 0 ? "Expired" : `${seconds}s left`}
	</span>;
}

export function isExpired(expiresAt: string): boolean {
	return new Date(expiresAt).getTime() <= Date.now();
}

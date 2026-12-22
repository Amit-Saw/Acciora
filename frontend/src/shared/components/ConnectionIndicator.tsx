import { useEffect, useState } from "react";

function onlineNow(): boolean {
	return typeof navigator === "undefined" ? true : navigator.onLine;
}

/** Real browser connectivity; live API/SSE state is added by later tasks. */
export function ConnectionIndicator() {
	const [online, setOnline] = useState(onlineNow);

	useEffect(() => {
		const update = () => setOnline(onlineNow());
		window.addEventListener("online", update);
		window.addEventListener("offline", update);
		return () => {
			window.removeEventListener("online", update);
			window.removeEventListener("offline", update);
		};
	}, []);

	return (
		<span className="inline-flex items-center gap-1.5 text-xs text-muted" role="status">
			<span className={`h-2 w-2 rounded-full ${online ? "bg-success" : "bg-danger"}`} aria-hidden="true" />
			{online ? "Online" : "Offline"}
		</span>
	);
}

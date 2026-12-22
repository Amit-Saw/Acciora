import { useEffect, useRef, useState } from "react";
import { useAuth } from "../auth/AuthContext";
import { notifyUnauthorized } from "../../shared/api/client";
import { applyTrackingEvent, initialTrackingState } from "./trackingState";
import type { TrackingState } from "./trackingState";
import { startTrackingStream } from "./trackingStream";
import type { ConnectionState } from "./trackingStream";

/** Opens one authenticated stream per order/token and closes it on unmount. */
export function useOrderTracking(orderId: string) {
	const { token } = useAuth();
	const [state, setState] = useState<TrackingState>(initialTrackingState);
	const [connection, setConnection] = useState<ConnectionState>("connecting");
	const stateRef = useRef(state);
	stateRef.current = state;

	useEffect(() => {
		if (!token || orderId === "") {
			return;
		}
		setState(initialTrackingState);
		const stream = startTrackingStream({
			orderId,
			token,
			onEvent: event => setState(current => applyTrackingEvent(current, event)),
			onConnection: setConnection,
			isTerminal: () => stateRef.current.terminal,
			onUnauthorized: notifyUnauthorized
		});
		return () => stream.close();
	}, [orderId, token]);

	return { state, connection };
}

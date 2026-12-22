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

	useEffect(() => {
		stateRef.current = state;
	}, [state]);

	useEffect(() => {
		if (!token || orderId === "") {
			return;
		}
		const stream = startTrackingStream({
			orderId,
			token,
			// A new order's first event starts from the initial state, never from
			// the previous order's snapshot.
			onEvent: event => setState(current => applyTrackingEvent(
				current.orderId === orderId ? current : initialTrackingState, event)),
			onConnection: setConnection,
			isTerminal: () => stateRef.current.terminal,
			onUnauthorized: notifyUnauthorized
		});
		return () => stream.close();
	}, [orderId, token]);

	return { state: state.orderId === orderId ? state : initialTrackingState, connection };
}

import { useEffect, useRef, useState } from "react";
import { ApiError } from "../../shared/api/client";
import { submitLocation } from "./riderApi";

export type LocationMode = "off" | "device" | "simulated";

/**
 * Shares the rider location every five seconds while open (FRONTEND.md 12.2).
 * Requests never overlap, updates stop on unmount or logout, and failures are
 * surfaced instead of silently continuing. Device and simulated coordinates
 * are labeled distinctly.
 */export function useLocationSharing(riderId: string, simulated: { lat: string; lng: string },
	intervalMs = 5_000) {
	const [mode, setMode] = useState<LocationMode>("off");
	const [error, setError] = useState<string | null>(null);
	const [lastSentAt, setLastSentAt] = useState<string | null>(null);
	const [lastPosition, setLastPosition] = useState<{ lat: number; lng: number; source: LocationMode } | null>(null);
	const inFlight = useRef(false);
	const { lat: simulatedLat, lng: simulatedLng } = simulated;

	useEffect(() => {
		if (mode === "off" || riderId === "") {
			return;
		}
		let cancelled = false;

		const send = async () => {
			if (inFlight.current || cancelled) {
				return;
			}
			inFlight.current = true;
			try {
				const position = mode === "device" ? await devicePosition()
					: simulatedPosition({ lat: simulatedLat, lng: simulatedLng });
				if (cancelled) {
					return;
				}
				if (position.error) {
					setError(position.error);
					return;
				}
				await submitLocation(riderId, position.lat, position.lng);
				if (!cancelled) {
					setError(null);
					setLastPosition({ lat: position.lat, lng: position.lng, source: mode });
					setLastSentAt(new Date().toISOString());
				}
			}
			catch (failure) {
				if (!cancelled) {
					setError(failure instanceof ApiError ? failure.message
						: failure instanceof GeolocationError ? failure.message
							: "Location update failed. Check your connection and coordinates.");
				}
			}
			finally {
				inFlight.current = false;
			}
		};

		void send();
		const timer = setInterval(() => { void send(); }, intervalMs);
		return () => {
			cancelled = true;
			clearInterval(timer);
		};
	}, [mode, riderId, simulatedLat, simulatedLng, intervalMs]);

	return {
		mode,
		error,
		lastSentAt,
		lastPosition,
		startDevice: () => { setError(null); setMode("device"); },
		startSimulated: () => {
			const position = simulatedPosition(simulated);
			if (position.error) {
				setError(position.error);
				return;
			}
			setError(null);
			setMode("simulated");
		},
		stop: () => setMode("off")
	};
}

class GeolocationError extends Error {
}

async function devicePosition(): Promise<{ lat: number; lng: number; error: string | null }> {
	if (typeof navigator === "undefined" || navigator.geolocation === undefined) {
		throw new GeolocationError("Device location is unavailable in this browser.");
	}
	return new Promise((resolve, reject) => {
		navigator.geolocation.getCurrentPosition(
			position => resolve({ lat: position.coords.latitude, lng: position.coords.longitude, error: null }),
			failure => reject(new GeolocationError(failure.code === 1
				? "Location permission was denied. You can use the labeled simulation instead."
				: "Device location could not be determined.")),
			{ enableHighAccuracy: false, timeout: 4_000, maximumAge: 0 });
	});
}

function simulatedPosition(simulated: { lat: string; lng: string }): {
	lat: number; lng: number; error: string | null;
} {
	const lat = Number(simulated.lat);
	const lng = Number(simulated.lng);
	if (simulated.lat.trim() === "" || simulated.lng.trim() === "" || !Number.isFinite(lat) || !Number.isFinite(lng)
		|| Math.abs(lat) > 90 || Math.abs(lng) > 180) {
		return { lat: 0, lng: 0,
			error: "Enter valid simulated coordinates (latitude -90..90, longitude -180..180)." };
	}
	return { lat, lng, error: null };
}

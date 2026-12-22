import { useEffect } from "react";
import { CircleMarker, MapContainer, Popup, TileLayer, useMap } from "react-leaflet";
import "leaflet/dist/leaflet.css";

interface Point {
	lat: number;
	lng: number;
}

export function TrackingMap({ rider, pickup, delivery }: {
	rider: Point | null;
	pickup: Point | null;
	delivery: Point | null;
}) {
	const center = rider ?? pickup ?? delivery ?? { lat: 21.1458, lng: 79.0882 };
	return <MapContainer center={[center.lat, center.lng]} zoom={14}
		className="h-72 w-full rounded-xl md:h-96" aria-label="Delivery tracking map">
		<TileLayer url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
			attribution="&copy; OpenStreetMap contributors" />
		{/* Circles avoid Leaflet's bundler-sensitive marker image assets. */}
		{pickup && <CircleMarker center={[pickup.lat, pickup.lng]} radius={8}
			pathOptions={{ color: "#d97706" }}><Popup>Restaurant pickup</Popup></CircleMarker>}
		{delivery && <CircleMarker center={[delivery.lat, delivery.lng]} radius={8}
			pathOptions={{ color: "#2563eb" }}><Popup>Delivery address</Popup></CircleMarker>}
		{rider && <CircleMarker center={[rider.lat, rider.lng]} radius={10}
			pathOptions={{ color: "#0f766e", fillOpacity: 0.8 }}><Popup>Rider</Popup></CircleMarker>}
		<Recenter point={center} />
	</MapContainer>;
}

function Recenter({ point }: { point: Point }) {
	const map = useMap();
	useEffect(() => {
		map.setView([point.lat, point.lng]);
	}, [map, point.lat, point.lng]);
	return null;
}

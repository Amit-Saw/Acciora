package com.acciora.tracking;

import com.acciora.order.domain.Order;
import com.acciora.order.domain.OrderStatus;
import com.acciora.rider.location.RiderLocation;
import com.acciora.rider.location.RiderLocationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/**
 * Deterministic ETA from straight-line distance with configured road and speed
 * approximations. Estimates only: no traffic, routing or guaranteed arrival is
 * implied.
 */
@Component
public class EtaCalculator {

	private final EtaProperties properties;

	private final RiderLocationProperties locationProperties;

	public EtaCalculator(EtaProperties properties, RiderLocationProperties locationProperties) {
		this.properties = properties;
		this.locationProperties = locationProperties;
	}

	public EtaEstimate calculate(Order order, RiderLocation riderLocation, Instant now) {
		if (order.getStatus() == OrderStatus.DELIVERED) {
			return new EtaEstimate(EtaAvailability.AVAILABLE, 0, order.getDeliveredAt(), EtaEstimate.METHOD, now);
		}
		if (order.getStatus() == OrderStatus.CANCELLED || riderLocation == null) {
			return EtaEstimate.unavailable(now);
		}
		boolean fresh = Duration.between(riderLocation.updatedAt(), now).getSeconds() < locationProperties
				.offlineThresholdSeconds();
		EtaAvailability availability = fresh ? EtaAvailability.AVAILABLE : EtaAvailability.STALE;

		double minutes;
		if (order.getStatus() == OrderStatus.PICKED_UP) {
			minutes = travelMinutes(riderLocation.latitude(), riderLocation.longitude(),
					order.getDeliveryLatitude(), order.getDeliveryLongitude());
		}
		else {
			double toRestaurant = travelMinutes(riderLocation.latitude(), riderLocation.longitude(),
					order.getPickupLatitude(), order.getPickupLongitude());
			double remainingPreparation = remainingPreparationMinutes(order, now);
			double toCustomer = travelMinutes(order.getPickupLatitude(), order.getPickupLongitude(),
					order.getDeliveryLatitude(), order.getDeliveryLongitude());
			// Preparation and pickup travel overlap, so take the maximum instead of summing both.
			minutes = Math.max(toRestaurant, remainingPreparation) + properties.pickupBufferMinutes() + toCustomer;
		}
		int rounded = (int) Math.ceil(Math.max(0, minutes));

		return new EtaEstimate(availability, rounded, now.plusSeconds(rounded * 60L), EtaEstimate.METHOD, now);
	}

	public double travelMinutes(double fromLatitude, double fromLongitude, double toLatitude, double toLongitude) {
		double roadKm = haversineKm(fromLatitude, fromLongitude, toLatitude, toLongitude) * properties.roadFactor();
		return roadKm / properties.averageSpeedKmh() * 60;
	}

	double haversineKm(double fromLatitude, double fromLongitude, double toLatitude, double toLongitude) {
		double deltaLat = Math.toRadians(toLatitude - fromLatitude);
		double deltaLon = Math.toRadians(toLongitude - fromLongitude);
		double a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2)
				+ Math.cos(Math.toRadians(fromLatitude)) * Math.cos(Math.toRadians(toLatitude))
				* Math.sin(deltaLon / 2) * Math.sin(deltaLon / 2);
		return 2 * properties.earthRadiusKm() * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
	}

	private double remainingPreparationMinutes(Order order, Instant now) {
		if (order.getReadyAt() != null) {
			return 0;
		}
		Instant start = (order.getAcceptedAt() != null) ? order.getAcceptedAt() : now;
		long elapsed = Duration.between(start, now).toMinutes();
		return Math.max(0, properties.preparationMinutes() - elapsed);
	}
}

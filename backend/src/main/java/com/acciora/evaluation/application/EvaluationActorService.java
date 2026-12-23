package com.acciora.evaluation.application;

import com.acciora.auth.application.TokenService;
import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.evaluation.api.dto.GenerateActorsRequest;
import com.acciora.evaluation.api.dto.GenerateActorsResponse;
import com.acciora.evaluation.api.dto.GenerateActorsResponse.Actor;
import com.acciora.evaluation.api.dto.GenerateActorsResponse.RiderActor;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.location.RiderLocationProperties;
import com.acciora.rider.location.RiderLocationStore;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.shared.error.ServiceUnavailableException;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@Validated
@ConditionalOnProperty(name = "acciora.evaluation.enabled", havingValue = "true")
public class EvaluationActorService {

	private static final Logger log = LoggerFactory.getLogger(EvaluationActorService.class);

	private final UserRepository users;
	private final RiderRepository riders;
	private final RestaurantRepository restaurants;
	private final CustomerRepository customers;
	private final TokenService tokens;
	private final RiderLocationStore locations;
	private final RiderLocationProperties locationProperties;

	private final long tokenExpirationSeconds;

	public EvaluationActorService(UserRepository users, RiderRepository riders,
			RestaurantRepository restaurants, CustomerRepository customers, TokenService tokens,
			RiderLocationStore locations, RiderLocationProperties locationProperties,
			@org.springframework.beans.factory.annotation.Value(
					"${acciora.evaluation.token-expiration-seconds:14400}") long tokenExpirationSeconds) {
		this.users = users;
		this.riders = riders;
		this.restaurants = restaurants;
		this.customers = customers;
		this.tokens = tokens;
		this.locations = locations;
		this.locationProperties = locationProperties;
		this.tokenExpirationSeconds = tokenExpirationSeconds;
	}

	@Transactional
	public GenerateActorsResponse generate(@Valid GenerateActorsRequest request) {
		List<RiderActor> riderActors = new ArrayList<>();
		List<Actor> restaurantActors = new ArrayList<>();
		List<Actor> customerActors = new ArrayList<>();
		List<UUID> initializedLocations = new ArrayList<>();
		registerRollbackCleanup(initializedLocations);

		for (int index = 0; index < request.riders(); index++) {
			User user = newUser(Role.RIDER);
			Rider rider = new Rider(user, "Evaluation rider", request.riderCapacity());
			rider.updateAvailability(true);
			riders.save(rider);
			riderActors.add(new RiderActor(rider.getId(), tokens.issue(user, rider.getId(), tokenExpirationSeconds),
					rider.getCapacity()));
		}
		for (int index = 0; index < request.restaurants(); index++) {
			User user = newUser(Role.RESTAURANT);
			Restaurant restaurant = restaurants.save(new Restaurant(user, "Evaluation kitchen",
					request.near().lat(), request.near().lng(), null));
			restaurantActors.add(new Actor(restaurant.getId(),
					tokens.issue(user, restaurant.getId(), tokenExpirationSeconds)));
		}
		for (int index = 0; index < request.customers(); index++) {
			User user = newUser(Role.CUSTOMER);
			Customer customer = customers.save(new Customer(user, "Evaluation customer"));
			customerActors.add(new Actor(customer.getId(),
					tokens.issue(user, customer.getId(), tokenExpirationSeconds)));
		}
		// Detect ordinary database constraint failures before creating ephemeral state.
		users.flush();
		for (RiderActor rider : riderActors) {
			// Register before writing: a connection failure may follow a successful Redis write.
			initializedLocations.add(rider.id());
			long sequence = locations.update(rider.id(), request.near().lat(), request.near().lng(), null,
					Duration.ofSeconds(locationProperties.offlineThresholdSeconds()));
			if (sequence == 0) {
				throw new ServiceUnavailableException("LOCATION_SERVICE_UNAVAILABLE",
						"The initial rider location could not be stored.");
			}
		}
		return new GenerateActorsResponse(List.copyOf(riderActors), List.copyOf(restaurantActors),
				List.copyOf(customerActors));
	}

	private User newUser(Role role) {
		// Deliberately unusable password hashes; evaluation authentication uses the
		// normal JWT issuer, without bulk password hashing or a shared login password.
		return users.save(new User(UUID.randomUUID() + "@eval.acciora.invalid",
				"!evaluation:" + UUID.randomUUID(), role, true));
	}

	private void registerRollbackCleanup(List<UUID> initializedLocations) {
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCompletion(int status) {
				if (status == STATUS_COMMITTED) {
					return;
				}
				for (UUID riderId : initializedLocations) {
					try {
						locations.remove(riderId);
					}
					catch (RuntimeException exception) {
						// Preserve the original transaction failure. If Redis is still
						// unavailable, freshness expires and GEO cleanup removes residue.
						log.warn("Evaluation location rollback cleanup failed for a newly generated rider",
								exception);
					}
				}
			}
		});
	}
}

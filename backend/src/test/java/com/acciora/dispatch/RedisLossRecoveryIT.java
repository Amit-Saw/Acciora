package com.acciora.dispatch;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.dispatch.application.DispatchRecoveryScheduler;
import com.acciora.dispatch.application.DispatchJobStore;
import com.acciora.dispatch.application.OfferAcceptanceService;
import com.acciora.dispatch.domain.DispatchJob;
import com.acciora.dispatch.messaging.DispatchStreamConsumer;
import com.acciora.dispatch.persistence.DispatchJobRepository;
import com.acciora.infrastructure.messaging.OutboxProperties;
import com.acciora.order.domain.Order;
import com.acciora.order.domain.OrderStatus;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.location.RiderLocationStore;
import com.acciora.rider.persistence.RiderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import com.github.dockerjava.api.model.ExposedPort;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.net.ServerSocket;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Testcontainers
@TestPropertySource(properties = { "acciora.test.redis-loss-isolated=true", "acciora.dispatch.stream-max-length=10" })
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RedisLossRecoveryIT {

	@Container
	static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(DockerImageName.parse("postgres:17"));

	@Container
	static final FixedPortRedis REDIS = new FixedPortRedis(availablePort());

	@DynamicPropertySource
	static void properties(DynamicPropertyRegistry registry) {
		byte[] secret = new byte[64];
		new SecureRandom().nextBytes(secret);
		String testSecret = Base64.getEncoder().encodeToString(secret);
		registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
		registry.add("spring.datasource.username", POSTGRES::getUsername);
		registry.add("spring.datasource.password", POSTGRES::getPassword);
		registry.add("spring.data.redis.url", () -> "redis://" + REDIS.getHost() + ":" + REDIS.getMappedPort(6379));
		registry.add("acciora.jwt.secret", () -> testSecret);
		registry.add("acciora.payment-webhook.secret", () -> testSecret);
		registry.add("acciora.outbox.poll-interval-ms", () -> "3600000");
		registry.add("acciora.dispatch.consume-interval-ms", () -> "3600000");
		registry.add("acciora.dispatch.recovery-interval-ms", () -> "3600000");
		registry.add("acciora.dispatch.expiration-interval-ms", () -> "3600000");
		registry.add("acciora.rider-location.cleanup-interval-ms", () -> "3600000");
		registry.add("acciora.tracking.heartbeat-interval-ms", () -> "3600000");
	}

	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private RiderRepository riders;
	@Autowired private OrderRepository orders;
	@Autowired private DispatchJobRepository jobs;
	@Autowired private RiderLocationStore locations;
	@Autowired private DispatchRecoveryScheduler recovery;
	@Autowired private DispatchJobStore jobStore;
	@Autowired private DispatchStreamConsumer consumer;
	@Autowired private OfferAcceptanceService acceptance;
	@Autowired private StringRedisTemplate redis;
	@Autowired private OutboxProperties outbox;
	@Autowired private JdbcTemplate jdbc;

	@Test
	void shouldRecreateAndDispatchAcceptedOrderWhoseStreamNotificationWasLost() {
		redis.delete(outbox.streamKey());
		User buyer = users.save(new User("reconcile-buyer@example.com", "unused", Role.CUSTOMER, true));
		Customer customer = customers.save(new Customer(buyer, "Buyer"));
		User owner = users.save(new User("reconcile-owner@example.com", "unused", Role.RESTAURANT, true));
		Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1458, 79.0882, null));
		User riderUser = users.save(new User("reconcile-rider@example.com", "unused", Role.RIDER, true));
		Rider rider = riders.saveAndFlush(new Rider(riderUser, "Rider", 1));
		rider.updateAvailability(true);
		riders.saveAndFlush(rider);
		Order order = new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2, null);
		Instant acceptedAt = Instant.now();
		order.confirmPayment(acceptedAt);
		order.transitionTo(OrderStatus.ACCEPTED, Role.RESTAURANT, acceptedAt, null);
		order.transitionTo(OrderStatus.READY, Role.RESTAURANT, acceptedAt, null);
		orders.saveAndFlush(order);
		locations.update(rider.getId(), 21.1459, 79.0883, null, Duration.ofSeconds(60));

		assertTrue(jobs.findByOrderId(order.getId()).isEmpty());
		assertEquals(1, recovery.recoverOnce());
		assertEquals("PENDING", jobs.findByOrderId(order.getId()).orElseThrow().getStatus().name());

		org.springframework.test.util.ReflectionTestUtils.setField(consumer, "idleSkips", 0);
		org.springframework.test.util.ReflectionTestUtils.setField(consumer, "idleRounds", 0);
		consumer.poll();

		assertEquals(1, jdbc.queryForObject("""
				SELECT count(*) FROM rider_offers ro
				JOIN dispatch_jobs dj ON dj.id = ro.dispatch_job_id
				WHERE dj.order_id = ?
				""", Integer.class, order.getId()));
		assertEquals("OFFER_PENDING", jobs.findByOrderId(order.getId()).orElseThrow().getStatus().name());
	}

	@Test
	void shouldRecoverPersistedJobAfterDisposableRedisLosesAllData() {
		User buyer = users.save(new User("redis-loss-buyer@example.com", "unused", Role.CUSTOMER, true));
		Customer customer = customers.save(new Customer(buyer, "Buyer"));
		User owner = users.save(new User("redis-loss-owner@example.com", "unused", Role.RESTAURANT, true));
		Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1458, 79.0882, null));
		User riderUser = users.save(new User("redis-loss-rider@example.com", "unused", Role.RIDER, true));
		Rider rider = riders.saveAndFlush(new Rider(riderUser, "Rider", 1));
		rider.updateAvailability(true);
		riders.saveAndFlush(rider);
		Order order = orders.saveAndFlush(new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2, null));
		order.confirmPayment(Instant.now());
		order.transitionTo(OrderStatus.ACCEPTED, Role.RESTAURANT, Instant.now(), null);
		orders.saveAndFlush(order);
		jobs.saveAndFlush(new DispatchJob(order));
		locations.update(rider.getId(), 21.1459, 79.0883, null, Duration.ofSeconds(60));

		assertEquals(1, recovery.recoverOnce());
		assertTrue(Boolean.TRUE.equals(redis.hasKey(outbox.streamKey())));
		Instant abandonedAt = Instant.now().minusSeconds(31);
		assertTrue(jobStore.claim(order.getId(), java.util.UUID.randomUUID(), abandonedAt,
				abandonedAt.plusSeconds(30)).isPresent());

		// This is a dedicated, ephemeral Testcontainers instance, never a shared or deployed Redis.
		String id = REDIS.getContainerId();
		var docker = DockerClientFactory.instance().client();
		int originalPort = REDIS.getMappedPort(6379);
		docker.killContainerCmd(id).exec();
		docker.startContainerCmd(id).exec();
		await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
			var restarted = docker.inspectContainerCmd(id).exec();
			assertTrue(Boolean.TRUE.equals(restarted.getState().getRunning()), REDIS.getLogs());
			var portBindings = restarted.getNetworkSettings().getPorts().getBindings();
			assertTrue(portBindings.containsKey(new ExposedPort(6379)), "Redis port was not published");
			String restartedPort = portBindings.get(new ExposedPort(6379))[0].getHostPortSpec();
			assertEquals(originalPort, Integer.parseInt(restartedPort), "Docker must preserve the published Redis port");
		});
		await().atMost(Duration.ofSeconds(30)).ignoreExceptions()
				.untilAsserted(() -> assertEquals("PONG", redis.execute((RedisCallback<String>) connection ->
						connection.ping())));

		assertFalse(Boolean.TRUE.equals(redis.hasKey(outbox.streamKey())));
		assertTrue(locations.find(rider.getId()).isEmpty());
		assertEquals("PROCESSING", jdbc.queryForObject(
				"SELECT status FROM dispatch_jobs WHERE order_id = ?", String.class, order.getId()));

		// The abandoned database lease is expired; a new location restores rider eligibility.
		locations.update(rider.getId(), 21.1459, 79.0883, null, Duration.ofSeconds(60));
		assertEquals(1, recovery.recoverOnce());
		assertEquals(1, recovery.recoverOnce());
		// Ignore idle backoff accumulated by startup scheduler runs; this poll is the subject.
		org.springframework.test.util.ReflectionTestUtils.setField(consumer, "idleSkips", 0);
		org.springframework.test.util.ReflectionTestUtils.setField(consumer, "idleRounds", 0);
		consumer.poll();
		assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM rider_offers WHERE dispatch_job_id = "
				+ "(SELECT id FROM dispatch_jobs WHERE order_id = ?)", Integer.class, order.getId()));
		var offerId = jdbc.queryForObject("SELECT ro.id FROM rider_offers ro"
				+ " JOIN dispatch_jobs dj ON ro.dispatch_job_id = dj.id"
				+ " WHERE dj.order_id = ? AND ro.rider_id = ?", java.util.UUID.class, order.getId(), rider.getId());
		var first = acceptance.accept(rider.getId(), offerId, riderUser.getId());
		var replay = acceptance.accept(rider.getId(), offerId, riderUser.getId());
		assertNotNull(first.assignmentId());
		assertEquals(first.assignmentId(), replay.assignmentId());
		assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM rider_assignments WHERE order_id = ?"
				+ " AND status = 'ACTIVE'", Integer.class, order.getId()));
		assertEquals(1, jdbc.queryForObject("SELECT active_assignments FROM riders WHERE id = ?",
				Integer.class, rider.getId()));

		long beforeProbes = redis.opsForStream().size(outbox.streamKey());
		for (int probe = 0; probe < 200; probe++) {
			redis.opsForStream().add(StreamRecords.newRecord().in(outbox.streamKey())
					.ofMap(Map.of("probe", Integer.toString(probe))));
		}
		assertEquals(beforeProbes + 200, redis.opsForStream().size(outbox.streamKey()));
		recovery.recoverOnce();
		assertTrue(redis.opsForStream().size(outbox.streamKey()) < beforeProbes + 200,
				"recovery must bound the dispatch stream's memory");
	}

	private static int availablePort() {
		try (ServerSocket socket = new ServerSocket(0)) {
			return socket.getLocalPort();
		}
		catch (IOException exception) {
			throw new UncheckedIOException(exception);
		}
	}

	static final class FixedPortRedis extends GenericContainer<FixedPortRedis> {

		FixedPortRedis(int port) {
			super(DockerImageName.parse("redis:8.2"));
			addFixedExposedPort(port, 6379);
		}
	}
}

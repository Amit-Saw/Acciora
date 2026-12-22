package com.acciora.dispatch.application;

import com.acciora.infrastructure.messaging.OutboxEventWriter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class OfferExpirationService {

	private static final int BATCH_SIZE = 100;

	private final JdbcTemplate jdbc;

	private final OutboxEventWriter outbox;

	private final Clock clock;

	public OfferExpirationService(JdbcTemplate jdbc, OutboxEventWriter outbox, Clock clock) {
		this.jdbc = jdbc;
		this.outbox = outbox;
		this.clock = clock;
	}

	/**
	 * Expires due pending offers and re-signals their dispatch jobs. Conditional
	 * updates make repeated execution (or competing instances) harmless.
	 */
	@Transactional
	public int expireDueOffers() {
		Instant now = clock.instant();
		record DueOffer(UUID id, UUID orderId, UUID dispatchJobId) {
		}
		List<DueOffer> due = jdbc.query("""
				SELECT id, order_id, dispatch_job_id FROM rider_offers
				WHERE status = 'PENDING' AND expires_at <= ?
				ORDER BY expires_at
				LIMIT ?
				FOR UPDATE SKIP LOCKED
				""",
				(resultSet, index) -> new DueOffer(resultSet.getObject("id", UUID.class),
						resultSet.getObject("order_id", UUID.class),
						resultSet.getObject("dispatch_job_id", UUID.class)),
				Timestamp.from(now), BATCH_SIZE);

		int expired = 0;
		for (DueOffer offer : due) {
			int offerUpdated = jdbc.update("""
					UPDATE rider_offers SET status = 'EXPIRED'
					WHERE id = ? AND status = 'PENDING' AND expires_at <= ?
					""", offer.id(), Timestamp.from(now));
			if (offerUpdated == 0) {
				continue; // accepted or expired concurrently
			}
			int jobUpdated = jdbc.update("""
					UPDATE dispatch_jobs
					SET status = 'WAITING_FOR_RIDER', next_attempt_at = ?, updated_at = ?
					WHERE id = ? AND status = 'OFFER_PENDING'
					""", Timestamp.from(now), Timestamp.from(now), offer.dispatchJobId());
			if (jobUpdated == 1) {
				outbox.dispatchRequested(offer.orderId(), offer.dispatchJobId(), now);
				expired++;
			}
		}
		return expired;
	}
}

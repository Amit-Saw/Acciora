package com.acciora.operations.persistence;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Read-only operational projections. Batch scans do not load entire entity graphs
 * into the persistence context; aggregates are evaluated in PostgreSQL.
 */
@Repository
public class OperationsRepository {

	private final EntityManager entityManager;

	public OperationsRepository(EntityManager entityManager) {
		this.entityManager = entityManager;
	}

	public Counts counts() {
		Object[] values = (Object[]) entityManager.createNativeQuery("""
				select
				 (select count(*) from orders),
				 (select count(*) from orders where status not in ('DELIVERED', 'CANCELLED')),
				 (select count(*) from orders where status = 'DELIVERED'),
				 (select count(*) from orders where status = 'CANCELLED'),
				 (select count(*) from riders),
				 (select count(*) from rider_assignments where status = 'ACTIVE'),
				 (select coalesce(sum(capacity), 0) from riders),
				 (select count(*) from dispatch_jobs where status in ('PENDING', 'WAITING_FOR_RIDER')),
				 (select count(*) from rider_offers where status = 'PENDING'),
				 (select count(*) from rider_offers where status = 'EXPIRED'),
				 (select count(*) from orders where payment_status = 'PAID'),
				 (select count(*) from orders where payment_status = 'PENDING')
				""").getSingleResult();
		long[] counts = new long[values.length];
		for (int index = 0; index < values.length; index++) {
			counts[index] = ((Number) values[index]).longValue();
		}
		return new Counts(counts[0], counts[1], counts[2], counts[3], counts[4], counts[5],
				counts[6], counts[7], counts[8], counts[9], counts[10], counts[11]);
	}

	public List<RiderState> riders(int offset, int limit) {
		return entityManager.createQuery("""
				select new com.acciora.operations.persistence.OperationsRepository$RiderState(
				 r.id, r.available, r.enabled, r.user.enabled, r.activeAssignments, r.capacity)
				from Rider r order by r.id
				""", RiderState.class).setFirstResult(offset).setMaxResults(limit).getResultList();
	}

	public List<ActiveOrder> activeOrders(int offset, int limit, Instant from, Instant to) {
		String query = """
				select new com.acciora.operations.persistence.OperationsRepository$ActiveOrder(o.id, o.status)
				from Order o where o.status not in ('DELIVERED', 'CANCELLED')
				""";
		if (from != null) {
			query += " and o.createdAt >= :from";
		}
		if (to != null) {
			query += " and o.createdAt <= :to";
		}
		var typedQuery = entityManager.createQuery(query + " order by o.createdAt desc, o.id", ActiveOrder.class);
		if (from != null) {
			typedQuery.setParameter("from", from);
		}
		if (to != null) {
			typedQuery.setParameter("to", to);
		}
		return typedQuery.setFirstResult(offset).setMaxResults(limit).getResultList();
	}

	public record RiderState(UUID id, boolean available, boolean enabled, boolean userEnabled,
			int activeAssignments, int capacity) {
	}

	public record ActiveOrder(UUID id, com.acciora.order.domain.OrderStatus status) {
	}

	public record Counts(long totalOrders, long activeOrders, long deliveredOrders, long cancelledOrders,
			long totalRiders, long activeAssignments, long totalCapacity, long pendingJobs, long pendingOffers,
			long expiredOffers, long confirmedOrders, long pendingOrders) {
	}
}

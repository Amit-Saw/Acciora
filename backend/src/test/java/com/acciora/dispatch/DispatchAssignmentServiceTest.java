package com.acciora.dispatch;

import com.acciora.dispatch.application.DispatchAssignmentService;
import com.acciora.dispatch.application.DispatchJobStore;
import com.acciora.dispatch.persistence.DispatchJobRepository;
import com.acciora.dispatch.persistence.RiderOfferRepository;
import com.acciora.order.domain.Order;
import com.acciora.order.domain.OrderStatus;
import com.acciora.order.domain.PaymentStatus;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.rider.application.RiderEligibilityService;
import com.acciora.rider.location.NearbyRider;
import com.acciora.rider.persistence.RiderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MockitoExtension.class)
class DispatchAssignmentServiceTest {

	@Mock
	private OrderRepository orders;

	@Mock
	private DispatchJobRepository jobs;

	@Mock
	private RiderOfferRepository offers;

	@Mock
	private RiderRepository riders;

	@Mock
	private RiderEligibilityService eligibility;

	@Mock
	private DispatchJobStore store;

	@Mock
	private TransactionTemplate transactions;

	@Test
	void shouldDiscoverCandidatesBeforeStartingWriteTransaction() {
		UUID orderId = UUID.randomUUID();
		UUID jobId = UUID.randomUUID();
		UUID leaseToken = UUID.randomUUID();
		UUID riderId = UUID.randomUUID();
		Order order = mock(Order.class);
		when(orders.findById(orderId)).thenReturn(Optional.of(order));
		when(order.getPaymentStatus()).thenReturn(PaymentStatus.PAID);
		when(order.getStatus()).thenReturn(OrderStatus.ACCEPTED);
		when(eligibility.eligibleNearbyRiders(anyDouble(), anyDouble(), eq(5.0), eq(50)))
				.thenReturn(List.of(new NearbyRider(riderId, 10.0)));
		when(store.attemptedRiderIds(jobId)).thenReturn(List.of());
		doReturn(true).when(transactions).execute(any());

		DispatchAssignmentService assignment = new DispatchAssignmentService(orders, jobs, offers, riders, eligibility,
				store, new DispatchProperties(5.0, 50, 30), Clock.systemUTC(), transactions);

		assertTrue(assignment.createOffer(orderId, jobId, leaseToken));

		InOrder callOrder = inOrder(eligibility, store, transactions);
		callOrder.verify(eligibility).eligibleNearbyRiders(anyDouble(), anyDouble(), eq(5.0), eq(50));
		callOrder.verify(store).attemptedRiderIds(jobId);
		callOrder.verify(transactions).execute(any());
	}
}

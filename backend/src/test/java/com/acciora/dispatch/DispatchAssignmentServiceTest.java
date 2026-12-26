package com.acciora.dispatch;

import com.acciora.dispatch.application.DispatchAssignmentService;
import com.acciora.dispatch.application.DispatchJobStore;
import com.acciora.dispatch.domain.DispatchJob;
import com.acciora.dispatch.domain.OfferStatus;
import com.acciora.dispatch.persistence.DispatchJobRepository;
import com.acciora.dispatch.persistence.RiderOfferRepository;
import com.acciora.order.domain.Order;
import com.acciora.order.domain.OrderStatus;
import com.acciora.order.domain.PaymentStatus;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.rider.application.RiderEligibilityService;
import com.acciora.rider.location.NearbyRider;
import com.acciora.rider.domain.Rider;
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
import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyIterable;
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
		Rider rider = mock(Rider.class);
		Order order = mock(Order.class);
		when(orders.findById(orderId)).thenReturn(Optional.of(order));
		when(order.getPaymentStatus()).thenReturn(PaymentStatus.PAID);
		when(order.getStatus()).thenReturn(OrderStatus.ACCEPTED);
		when(eligibility.eligibleNearbyRiders(anyDouble(), anyDouble(), eq(5.0), eq(50)))
				.thenReturn(List.of(new NearbyRider(riderId, 10.0)));
		when(store.attemptedRiderIds(jobId)).thenReturn(List.of());
		when(riders.findAllById(anyIterable())).thenReturn(List.of(rider));
		when(rider.getId()).thenReturn(riderId);
		when(rider.isEnabled()).thenReturn(true);
		when(rider.isAvailable()).thenReturn(true);
		when(rider.getActiveAssignments()).thenReturn(0);
		when(rider.getCapacity()).thenReturn(1);
		when(offers.countPendingOffersByRiderIds(anyCollection(), any())).thenReturn(List.of());
		doReturn(true).when(transactions).execute(any());

		DispatchAssignmentService assignment = new DispatchAssignmentService(orders, jobs, offers, riders, eligibility,
				store, new DispatchProperties(5.0, 50, 30), Clock.systemUTC(), transactions);

		assertTrue(assignment.createOffer(orderId, jobId, leaseToken));

		InOrder callOrder = inOrder(eligibility, store, transactions);
		callOrder.verify(eligibility).eligibleNearbyRiders(anyDouble(), anyDouble(), eq(5.0), eq(50));
		callOrder.verify(store).attemptedRiderIds(jobId);
		callOrder.verify(transactions).execute(any());
	}

	@Test
	void shouldKeepNearestRiderEligibleWhenPendingOffersLeaveCapacity() {
		UUID orderId = UUID.randomUUID();
		UUID jobId = UUID.randomUUID();
		UUID leaseToken = UUID.randomUUID();
		UUID nearestId = UUID.randomUUID();
		UUID fartherId = UUID.randomUUID();
		Order order = mock(Order.class);
		Rider nearest = mock(Rider.class);
		Rider farther = mock(Rider.class);
		DispatchJob job = mock(DispatchJob.class);
		when(orders.findById(orderId)).thenReturn(Optional.of(order));
		when(order.getId()).thenReturn(orderId);
		when(orders.findByIdForUpdate(orderId)).thenReturn(Optional.of(order));
		when(order.getPaymentStatus()).thenReturn(PaymentStatus.PAID);
		when(order.getStatus()).thenReturn(OrderStatus.ACCEPTED);
		when(order.getPickupLatitude()).thenReturn(21.0);
		when(order.getPickupLongitude()).thenReturn(79.0);
		when(eligibility.eligibleNearbyRiders(anyDouble(), anyDouble(), eq(5.0), eq(50)))
				.thenReturn(List.of(new NearbyRider(nearestId, 10.0), new NearbyRider(fartherId, 20.0)));
		when(store.attemptedRiderIds(jobId)).thenReturn(List.of());
		when(jobs.findByIdForUpdate(jobId)).thenReturn(Optional.of(job));
		when(job.getOrder()).thenReturn(order);
		when(store.nextAttemptNumber(jobId)).thenReturn(1);
		when(store.markOfferPending(eq(jobId), eq(leaseToken), any(Instant.class))).thenReturn(true);
		when(offers.existsByOrderIdAndStatus(orderId, OfferStatus.PENDING)).thenReturn(false);
		when(nearest.getId()).thenReturn(nearestId);
		when(farther.getId()).thenReturn(fartherId);
		when(riders.findAllById(anyIterable())).thenReturn(List.of(nearest, farther));
		when(riders.findByIdForUpdate(nearestId)).thenReturn(Optional.of(nearest));
		when(nearest.isEnabled()).thenReturn(true);
		when(nearest.isAvailable()).thenReturn(true);
		when(nearest.getCapacity()).thenReturn(2);
		when(nearest.getActiveAssignments()).thenReturn(0);
		when(offers.countPendingOffersByRiderIds(anyCollection(), any()))
				.thenReturn(List.<Object[]>of(new Object[] { nearestId, 1L }));
		when(offers.countByRiderIdAndStatusAndExpiresAtAfter(eq(nearestId), eq(OfferStatus.PENDING), any()))
				.thenReturn(1L);
		doAnswer(invocation -> invocation.<org.springframework.transaction.support.TransactionCallback<Boolean>>getArgument(0)
				.doInTransaction(null)).when(transactions).execute(any());

		DispatchAssignmentService assignment = new DispatchAssignmentService(orders, jobs, offers, riders, eligibility,
				store, new DispatchProperties(5.0, 50, 30), Clock.systemUTC(), transactions);

		assertTrue(assignment.createOffer(orderId, jobId, leaseToken));
		verify(riders).findByIdForUpdate(nearestId);
		verify(offers).saveAndFlush(argThat(offer -> offer.getRider().equals(nearest)));
	}

	@Test
	void shouldTryFartherCandidateWhenNearestRiderHasNoReservedCapacity() {
		UUID orderId = UUID.randomUUID();
		UUID jobId = UUID.randomUUID();
		UUID leaseToken = UUID.randomUUID();
		UUID nearestId = UUID.randomUUID();
		UUID fartherId = UUID.randomUUID();
		Order order = mock(Order.class);
		Rider nearest = mock(Rider.class);
		Rider farther = mock(Rider.class);
		DispatchJob job = mock(DispatchJob.class);
		when(orders.findById(orderId)).thenReturn(Optional.of(order));
		when(order.getId()).thenReturn(orderId);
		when(orders.findByIdForUpdate(orderId)).thenReturn(Optional.of(order));
		when(order.getPaymentStatus()).thenReturn(PaymentStatus.PAID);
		when(order.getStatus()).thenReturn(OrderStatus.ACCEPTED);
		when(eligibility.eligibleNearbyRiders(anyDouble(), anyDouble(), eq(5.0), eq(50)))
				.thenReturn(List.of(new NearbyRider(nearestId, 10.0), new NearbyRider(fartherId, 20.0)));
		when(store.attemptedRiderIds(jobId)).thenReturn(List.of());
		when(jobs.findByIdForUpdate(jobId)).thenReturn(Optional.of(job));
		when(job.getOrder()).thenReturn(order);
		when(store.nextAttemptNumber(jobId)).thenReturn(1);
		when(store.markOfferPending(eq(jobId), eq(leaseToken), any(Instant.class))).thenReturn(true);
		when(offers.existsByOrderIdAndStatus(orderId, OfferStatus.PENDING)).thenReturn(false);
		when(nearest.getId()).thenReturn(nearestId);
		when(farther.getId()).thenReturn(fartherId);
		when(riders.findAllById(anyIterable())).thenReturn(List.of(nearest, farther));
		when(riders.findByIdForUpdate(fartherId)).thenReturn(Optional.of(farther));
		when(nearest.isEnabled()).thenReturn(true);
		when(nearest.isAvailable()).thenReturn(true);
		when(nearest.getCapacity()).thenReturn(1);
		when(nearest.getActiveAssignments()).thenReturn(0);
		when(farther.isEnabled()).thenReturn(true);
		when(farther.isAvailable()).thenReturn(true);
		when(farther.getCapacity()).thenReturn(1);
		when(farther.getActiveAssignments()).thenReturn(0);
		when(offers.countPendingOffersByRiderIds(anyCollection(), any()))
				.thenReturn(List.<Object[]>of(new Object[] { nearestId, 1L }));
		when(offers.countByRiderIdAndStatusAndExpiresAtAfter(eq(fartherId), eq(OfferStatus.PENDING), any()))
				.thenReturn(0L);
		doAnswer(invocation -> invocation.<org.springframework.transaction.support.TransactionCallback<Boolean>>getArgument(0)
				.doInTransaction(null)).when(transactions).execute(any());

		DispatchAssignmentService assignment = new DispatchAssignmentService(orders, jobs, offers, riders, eligibility,
				store, new DispatchProperties(5.0, 50, 30), Clock.systemUTC(), transactions);

		assertTrue(assignment.createOffer(orderId, jobId, leaseToken));
		verify(offers).saveAndFlush(argThat(offer -> offer.getRider().equals(farther)));
	}
}

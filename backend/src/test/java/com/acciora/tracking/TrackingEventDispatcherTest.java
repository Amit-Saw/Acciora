package com.acciora.tracking;

import com.acciora.dispatch.persistence.RiderAssignmentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TrackingEventDispatcherTest {

	@Mock
	private TrackingSubscriptionRegistry registry;

	@Mock
	private TrackingSnapshotService snapshots;

	@Mock
	private RiderAssignmentRepository assignments;

	@Test
	void shouldNotQueryAssignmentsForRiderLocationWhenNoLocalSubscribersExist() {
		when(registry.hasSubscribers()).thenReturn(false);
		TrackingEventDispatcher dispatcher = new TrackingEventDispatcher(registry, snapshots, assignments,
				new JsonMapper());
		UUID riderId = UUID.randomUUID();

		dispatcher.dispatch("""
				{"aggregate_type":"RIDER","event_type":"RIDER_LOCATION","aggregate_id":"%s"}
				""".formatted(riderId));

		verify(assignments, never()).findAllByRiderIdAndStatus(any(), any());
	}
}

package com.acciora.tracking;

import com.acciora.dispatch.domain.AssignmentStatus;
import com.acciora.dispatch.persistence.RiderAssignmentRepository;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Distributes tracking notifications to local SSE subscribers. Notifications
 * are only hints: the authoritative snapshot is rebuilt before it is sent, so a
 * lost or duplicate message cannot corrupt client state.
 */
@Component
public class TrackingEventDispatcher implements MessageListener {

	private final TrackingSubscriptionRegistry registry;

	private final TrackingSnapshotService snapshots;

	private final RiderAssignmentRepository assignments;

	private final ObjectMapper mapper;

	public TrackingEventDispatcher(TrackingSubscriptionRegistry registry, TrackingSnapshotService snapshots,
			RiderAssignmentRepository assignments, ObjectMapper mapper) {
		this.registry = registry;
		this.snapshots = snapshots;
		this.assignments = assignments;
		this.mapper = mapper;
	}

	@Override
	public void onMessage(Message message, byte[] pattern) {
		dispatch(new String(message.getBody(), StandardCharsets.UTF_8));
	}

	public void dispatch(String json) {
		JsonNode root;
		try {
			root = mapper.readTree(json);
		}
		catch (RuntimeException exception) {
			return; // malformed notification; snapshots remain authoritative
		}
		String aggregateType = root.path("aggregate_type").asText();
		UUID aggregateId;
		try {
			aggregateId = UUID.fromString(root.path("aggregate_id").asText());
		}
		catch (IllegalArgumentException exception) {
			return;
		}
		List<UUID> orderIds = switch (aggregateType) {
			case "ORDER" -> List.of(aggregateId);
			case "RIDER" -> assignments.findAllByRiderIdAndStatus(aggregateId, AssignmentStatus.ACTIVE).stream()
					.map(assignment -> assignment.getOrder().getId())
					.toList();
			default -> List.of();
		};
		orderIds.forEach(this::pushToSubscribers);
	}

	private void pushToSubscribers(UUID orderId) {
		var emitters = registry.emitters(orderId);
		if (emitters.isEmpty()) {
			return;
		}
		Optional<TrackingSnapshot> snapshot = snapshots.snapshotForOrder(orderId);
		if (snapshot.isEmpty()) {
			emitters.forEach(emitter -> {
				emitter.complete();
				registry.unregister(orderId, emitter);
			});
			return;
		}
		TrackingSnapshot value = snapshot.get();
		for (SseEmitter emitter : emitters) {
			boolean sent = registry.send(emitter, "order_update", value);
			if (!sent || value.isTerminal()) {
				emitter.complete();
				registry.unregister(orderId, emitter);
			}
		}
	}
}

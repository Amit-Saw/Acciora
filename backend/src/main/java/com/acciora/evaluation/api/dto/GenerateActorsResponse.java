package com.acciora.evaluation.api.dto;

import java.util.List;
import java.util.UUID;

public record GenerateActorsResponse(List<RiderActor> riders, List<Actor> restaurants, List<Actor> customers) {

	public record Actor(UUID id, String token) {
	}

	public record RiderActor(UUID id, String token, int capacity) {
	}
}

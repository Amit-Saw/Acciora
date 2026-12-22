package com.acciora.evaluation.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

public record GenerateActorsRequest(
		@NotNull @Min(0) @Max(1000) @JsonDeserialize(using = StrictIntegerDeserializer.class) Integer riders,
		@NotNull @Min(0) @Max(1000) @JsonDeserialize(using = StrictIntegerDeserializer.class) Integer restaurants,
		@NotNull @Min(0) @Max(1000) @JsonDeserialize(using = StrictIntegerDeserializer.class) Integer customers,
		@NotNull @Valid Near near,
		@NotNull @Min(1) @JsonDeserialize(using = StrictIntegerDeserializer.class) Integer riderCapacity) {

	@AssertTrue(message = "At most 1000 actors may be generated per request.")
	public boolean isWithinActorLimit() {
		return riders == null || restaurants == null || customers == null
				|| (long) riders + restaurants + customers <= 1000;
	}

	public record Near(
			@NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double lat,
			@NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double lng) {
	}
}

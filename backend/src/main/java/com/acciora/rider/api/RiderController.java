package com.acciora.rider.api;

import com.acciora.rider.api.dto.RiderAvailabilityRequest;
import com.acciora.rider.api.dto.RiderLocationRequest;
import com.acciora.rider.api.dto.RiderLocationResponse;
import com.acciora.rider.api.dto.RiderProfileResponse;
import com.acciora.rider.application.RiderService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/riders")
public class RiderController {

	private final RiderService riderService;

	public RiderController(RiderService riderService) {
		this.riderService = riderService;
	}

	@PostMapping("/{id}/location")
	@PreAuthorize("hasRole('RIDER')")
	public RiderLocationResponse updateLocation(@PathVariable UUID id,
			@Valid @RequestBody RiderLocationRequest request, @AuthenticationPrincipal Jwt jwt) {
		return riderService.updateLocation(jwt, id, request);
	}

	@GetMapping("/{id}")
	@PreAuthorize("hasAnyRole('RIDER', 'ADMIN')")
	public RiderProfileResponse profile(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
		return riderService.profile(jwt, id);
	}

	@PatchMapping("/{id}/availability")
	@PreAuthorize("hasRole('RIDER')")
	public RiderProfileResponse updateAvailability(@PathVariable UUID id,
			@Valid @RequestBody RiderAvailabilityRequest request, @AuthenticationPrincipal Jwt jwt) {
		return riderService.updateAvailability(jwt, id, request.available());
	}
}

package com.acciora.dispatch.api;

import com.acciora.auth.domain.Role;
import com.acciora.dispatch.api.dto.RiderAssignmentsResponse;
import com.acciora.dispatch.application.RiderAssignmentQueryService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/riders")
@Validated
public class RiderAssignmentController {

	private final RiderAssignmentQueryService assignmentQueryService;

	public RiderAssignmentController(RiderAssignmentQueryService assignmentQueryService) {
		this.assignmentQueryService = assignmentQueryService;
	}

	@GetMapping("/{id}/assignments")
	@PreAuthorize("hasAnyRole('RIDER', 'ADMIN')")
	public RiderAssignmentsResponse assignments(@PathVariable UUID id,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
			@AuthenticationPrincipal Jwt jwt) {
		return assignmentQueryService.list(id, UUID.fromString(jwt.getSubject()),
				Role.valueOf(jwt.getClaimAsString("role")), page, size);
	}
}

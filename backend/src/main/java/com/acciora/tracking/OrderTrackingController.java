package com.acciora.tracking;

import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
public class OrderTrackingController {

	private final OrderTrackingService trackingService;

	public OrderTrackingController(OrderTrackingService trackingService) {
		this.trackingService = trackingService;
	}

	@GetMapping(path = "/{id}/track", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
	public SseEmitter track(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
		return trackingService.subscribe(id, jwt);
	}
}

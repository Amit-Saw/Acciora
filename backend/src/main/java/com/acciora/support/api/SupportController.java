package com.acciora.support.api;

import com.acciora.support.api.dto.SupportAnswerResponse;
import com.acciora.support.api.dto.SupportQuestionRequest;
import com.acciora.support.application.SupportService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/support")
public class SupportController {

	private final SupportService supportService;

	public SupportController(SupportService supportService) {
		this.supportService = supportService;
	}

	@PostMapping("/ask")
	public SupportAnswerResponse ask(@Valid @RequestBody SupportQuestionRequest request,
			@AuthenticationPrincipal Jwt jwt) {
		return supportService.ask(jwt, request);
	}
}

package com.acciora.evaluation.api;

import com.acciora.evaluation.api.dto.GenerateActorsRequest;
import com.acciora.evaluation.api.dto.GenerateActorsResponse;
import com.acciora.evaluation.application.EvaluationActorService;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/eval/actors")
@ConditionalOnProperty(name = "acciora.evaluation.enabled", havingValue = "true")
public class EvaluationController {

	private final EvaluationActorService actors;

	public EvaluationController(EvaluationActorService actors) {
		this.actors = actors;
	}

	@PostMapping
	public GenerateActorsResponse generate(@Valid @RequestBody GenerateActorsRequest request) {
		return actors.generate(request);
	}
}

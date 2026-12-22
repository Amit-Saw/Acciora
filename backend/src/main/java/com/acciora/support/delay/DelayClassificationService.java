package com.acciora.support.delay;

import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class DelayClassificationService {

	private final DelayEvidenceCollector collector;

	private final DelayClassifier classifier;

	public DelayClassificationService(DelayEvidenceCollector collector, DelayClassifier classifier) {
		this.collector = collector;
		this.classifier = classifier;
	}

	public DelayResult classifyOrder(UUID orderId) {
		return classifier.classify(collector.collect(orderId));
	}
}

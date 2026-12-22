package com.acciora.payment.api;

import com.acciora.payment.api.dto.PaymentResponse;
import com.acciora.payment.application.PaymentService;
import com.acciora.payment.application.WebhookSignatureException;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

	private final PaymentService paymentService;

	public PaymentController(PaymentService paymentService) {
		this.paymentService = paymentService;
	}

	@PostMapping("/webhook")
	public PaymentResponse webhook(@RequestHeader HttpHeaders headers,
			@RequestBody(required = false) byte[] rawBody) {
		List<String> signatures = headers.get("X-Signature");
		if (signatures == null || signatures.size() != 1) {
			throw new WebhookSignatureException("INVALID_WEBHOOK_SIGNATURE", "The payment signature is invalid.");
		}
		return paymentService.process(rawBody, signatures.getFirst());
	}
}

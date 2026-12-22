package com.acciora.payment.application;

import com.acciora.infrastructure.messaging.OutboxEventWriter;
import com.acciora.order.domain.Order;
import com.acciora.order.domain.PaymentStatus;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.payment.api.dto.PaymentResponse;
import com.acciora.payment.api.dto.PaymentWebhookEvent;
import com.acciora.payment.domain.Payment;
import com.acciora.payment.domain.PaymentEvent;
import com.acciora.payment.persistence.PaymentEventRepository;
import com.acciora.payment.persistence.PaymentRepository;
import com.acciora.shared.error.BusinessConflictException;
import com.acciora.shared.error.MalformedRequestException;
import com.acciora.shared.error.ResourceNotFoundException;
import com.acciora.shared.hashing.Hashing;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
public class PaymentService {

	private static final String SUPPORTED_TYPE = "payment.succeeded";

	private static final String PROCESSED = "PROCESSED";

	private static final String IGNORED = "IGNORED";

	private final PaymentSignatureVerifier signatureVerifier;

	private final PaymentEventRepository paymentEvents;

	private final PaymentRepository payments;

	private final OrderRepository orders;

	private final OutboxEventWriter outbox;

	private final ObjectMapper strictMapper;

	private final Clock clock;

	public PaymentService(PaymentSignatureVerifier signatureVerifier, PaymentEventRepository paymentEvents,
			PaymentRepository payments, OrderRepository orders, OutboxEventWriter outbox, ObjectMapper mapper,
			Clock clock) {
		this.signatureVerifier = signatureVerifier;
		this.paymentEvents = paymentEvents;
		this.payments = payments;
		this.orders = orders;
		this.outbox = outbox;
		this.clock = clock;
		this.strictMapper = mapper.rebuild()
				.enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
				.enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
				.build();
	}

	@Transactional
	public PaymentResponse process(byte[] rawBody, String signatureHeader) {
		// Authenticate the original bytes before any JSON parsing.
		signatureVerifier.verify(signatureHeader, rawBody);

		PaymentWebhookEvent event = parse(rawBody);
		String eventId = requiredText(event.id(), "id", 255);
		String type = requiredText(event.type(), "type", 100);
		String canonicalHash = canonicalHash(event);
		Instant now = clock.instant();
		UUID eventRowId = UUID.randomUUID();

		if (!SUPPORTED_TYPE.equals(type)) {
			return recordIgnored(eventRowId, eventId, type, canonicalHash, now);
		}
		if (event.data() == null || event.data().orderId() == null) {
			throw new MalformedRequestException("The payment event is missing order_id.");
		}
		Order order = orders.findByIdForUpdate(event.data().orderId())
				.orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND",
						"The referenced order does not exist."));

		int claimed = paymentEvents.tryInsert(eventRowId, eventId, order.getId(), type, canonicalHash, now);
		if (claimed == 0) {
			PaymentEvent existing = paymentEvents.findByExternalEventIdForUpdate(eventId)
					.orElseThrow(() -> new IllegalStateException("Payment event disappeared after conflict."));
			if (!existing.getPayloadHash().equals(canonicalHash)) {
				throw eventConflict();
			}
			return new PaymentResponse(eventId, order.getId(), PROCESSED, order.getPaymentStatus().name(), true);
		}

		BigDecimal amount = event.data().amount();
		if (amount == null || amount.signum() < 0 || amount.stripTrailingZeros().scale() > 2) {
			throw new MalformedRequestException("The payment amount is invalid.");
		}
		if (amount.compareTo(order.getTotal()) != 0) {
			throw new BusinessConflictException("PAYMENT_AMOUNT_MISMATCH",
					"The paid amount does not match the order total.");
		}
		if (event.data().currency() != null && !event.data().currency().equalsIgnoreCase(order.getCurrency())) {
			throw new BusinessConflictException("PAYMENT_AMOUNT_MISMATCH",
					"The paid currency does not match the order currency.");
		}

		PaymentEvent claimedEvent = paymentEvents.findById(eventRowId).orElseThrow();
		if (order.getPaymentStatus() == PaymentStatus.PAID) {
			claimedEvent.markProcessed(now);
			return new PaymentResponse(eventId, order.getId(), PROCESSED, PaymentStatus.PAID.name(), true);
		}

		// A late payment updates only payment state; it never reopens a cancelled order or starts dispatch.
		order.confirmPayment(now);
		payments.save(new Payment(order, eventId, amount.setScale(2), order.getCurrency(), now));
		claimedEvent.markProcessed(now);
		outbox.paymentConfirmed(order.getId(), now);

		return new PaymentResponse(eventId, order.getId(), PROCESSED, PaymentStatus.PAID.name(), false);
	}

	private PaymentResponse recordIgnored(UUID eventRowId, String eventId, String type, String canonicalHash,
			Instant now) {
		int claimed = paymentEvents.tryInsert(eventRowId, eventId, null, type, canonicalHash, now);
		if (claimed == 0) {
			PaymentEvent existing = paymentEvents.findByExternalEventIdForUpdate(eventId)
					.orElseThrow(() -> new IllegalStateException("Payment event disappeared after conflict."));
			if (!existing.getPayloadHash().equals(canonicalHash)) {
				throw eventConflict();
			}
			return new PaymentResponse(eventId, null, IGNORED, null, true);
		}
		paymentEvents.findById(eventRowId).orElseThrow().markIgnored(now);
		return new PaymentResponse(eventId, null, IGNORED, null, false);
	}

	private PaymentWebhookEvent parse(byte[] rawBody) {
		if (rawBody == null || rawBody.length == 0) {
			throw new MalformedRequestException("The payment event body is missing.");
		}
		try {
			JsonNode root = strictMapper.readTree(rawBody);
			if (root == null || !root.isObject()) {
				throw new MalformedRequestException("The payment event body must be a JSON object.");
			}
			return strictMapper.treeToValue(root, PaymentWebhookEvent.class);
		}
		catch (JacksonException exception) {
			throw new MalformedRequestException("The payment event body is malformed.");
		}
	}

	private String canonicalHash(PaymentWebhookEvent event) {
		PaymentWebhookEvent.PaymentData data = event.data();
		String order = (data == null || data.orderId() == null) ? "" : data.orderId().toString();
		String amount = (data == null || data.amount() == null) ? ""
				: data.amount().stripTrailingZeros().toPlainString();
		String currency = (data == null || data.currency() == null) ? ""
				: data.currency().toUpperCase(Locale.ROOT);

		return Hashing.sha256Hex(String.join("|", String.valueOf(event.type()), order, amount, currency));
	}

	private String requiredText(String value, String field, int maxLength) {
		if (value == null || value.isBlank() || value.length() > maxLength) {
			throw new MalformedRequestException("The payment event field '" + field + "' is missing or invalid.");
		}
		return value;
	}

	private BusinessConflictException eventConflict() {
		return new BusinessConflictException("PAYMENT_EVENT_CONFLICT",
				"This event identifier was already used with different content.");
	}
}

package com.acciora.shared.error;

import com.acciora.payment.application.WebhookSignatureException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(WebhookSignatureException.class)	ResponseEntity<ErrorResponse> handleWebhookSignature(WebhookSignatureException exception,
			HttpServletRequest request) {
		return build(request, HttpStatus.UNAUTHORIZED, exception.getCode(), exception.getMessage());
	}

	@ExceptionHandler(ServiceUnavailableException.class)
	ResponseEntity<ErrorResponse> handleServiceUnavailable(ServiceUnavailableException exception,
			HttpServletRequest request) {
		return build(request, HttpStatus.SERVICE_UNAVAILABLE, exception.getCode(), exception.getMessage());
	}

	@ExceptionHandler(RedisConnectionFailureException.class)
	ResponseEntity<ErrorResponse> handleRedisFailure(RedisConnectionFailureException exception,
			HttpServletRequest request) {
		log.warn("Redis unavailable for request {}", request.getRequestURI());
		return build(request, HttpStatus.SERVICE_UNAVAILABLE, "LOCATION_SERVICE_UNAVAILABLE",
				"The location service is temporarily unavailable.");
	}

	@ExceptionHandler(PessimisticLockingFailureException.class)
	ResponseEntity<ErrorResponse> handleLockFailure(PessimisticLockingFailureException exception,
			HttpServletRequest request) {
		log.warn("Database lock unavailable for request {}", request.getRequestURI());
		return build(request, HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE",
				"The order is temporarily busy. Please retry.");
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException exception,
			HttpServletRequest request) {
		List<ErrorResponse.Detail> details = exception.getBindingResult().getFieldErrors().stream()
				.map(error -> new ErrorResponse.Detail(error.getField(), error.getDefaultMessage()))
				.toList();

		return build(request, HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Request validation failed.", details);
	}

	@ExceptionHandler(MalformedRequestException.class)
	ResponseEntity<ErrorResponse> handleMalformedRequest(MalformedRequestException exception,
			HttpServletRequest request) {
		return build(request, HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", exception.getMessage());
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException exception,
			HttpServletRequest request) {
		return build(request, HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST",
				"The request body is missing or malformed.");
	}

	@ExceptionHandler(EmailAlreadyExistsException.class)
	ResponseEntity<ErrorResponse> handleEmailExists(EmailAlreadyExistsException exception,
			HttpServletRequest request) {
		return build(request, HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS", exception.getMessage());
	}

	@ExceptionHandler(InvalidCredentialsException.class)
	ResponseEntity<ErrorResponse> handleInvalidCredentials(InvalidCredentialsException exception,
			HttpServletRequest request) {
		return build(request, HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", exception.getMessage());
	}

	@ExceptionHandler(ForbiddenOperationException.class)
	ResponseEntity<ErrorResponse> handleForbidden(ForbiddenOperationException exception,
			HttpServletRequest request) {
		return build(request, HttpStatus.FORBIDDEN, "ACCESS_DENIED", exception.getMessage());
	}

	@ExceptionHandler(AccessDeniedException.class)
	ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException exception, HttpServletRequest request) {
		return build(request, HttpStatus.FORBIDDEN, "ACCESS_DENIED",
				"You do not have permission to perform this operation.");
	}

	@ExceptionHandler(InvalidRequestException.class)
	ResponseEntity<ErrorResponse> handleInvalidRequest(InvalidRequestException exception,
			HttpServletRequest request) {
		return build(request, HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", exception.getMessage(),
				exception.getDetails());
	}

	@ExceptionHandler(BusinessConflictException.class)
	ResponseEntity<ErrorResponse> handleBusinessConflict(BusinessConflictException exception,
			HttpServletRequest request) {
		return build(request, HttpStatus.CONFLICT, exception.getCode(), exception.getMessage());
	}

	@ExceptionHandler(ResourceNotFoundException.class)
	ResponseEntity<ErrorResponse> handleResourceNotFound(ResourceNotFoundException exception,
			HttpServletRequest request) {
		return build(request, HttpStatus.NOT_FOUND, exception.getCode(), exception.getMessage());
	}

	@ExceptionHandler(ConstraintViolationException.class)
	ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException exception,
			HttpServletRequest request) {
		List<ErrorResponse.Detail> details = exception.getConstraintViolations().stream()
				.map(violation -> new ErrorResponse.Detail(violation.getPropertyPath().toString(),
						violation.getMessage()))
				.toList();

		return build(request, HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Request validation failed.", details);
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException exception,
			HttpServletRequest request) {
		List<ErrorResponse.Detail> details = List.of(
				new ErrorResponse.Detail(exception.getName(), "Value has an invalid format."));

		return build(request, HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Request validation failed.", details);
	}

	@ExceptionHandler(NoResourceFoundException.class)
	ResponseEntity<ErrorResponse> handleNotFound(NoResourceFoundException exception, HttpServletRequest request) {
		return build(request, HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "The requested resource does not exist.");
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<ErrorResponse> handleUnexpected(Exception exception, HttpServletRequest request) {
		log.error("Unhandled exception for request {}", request.getRequestURI(), exception);

		return build(request, HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "An unexpected error occurred.");
	}

	private ResponseEntity<ErrorResponse> build(HttpServletRequest request, HttpStatus status, String code,
			String message) {
		return build(request, status, code, message, List.of());
	}

	private ResponseEntity<ErrorResponse> build(HttpServletRequest request, HttpStatus status, String code,
			String message, List<ErrorResponse.Detail> details) {
		return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON)
				.body(ErrorResponse.of(request, status.value(), code, message, details));
	}

}

package com.sukiri.pos.exceptions;

import com.sukiri.pos.security.CurrentUser;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException.ConstraintKind;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Turns every exception into a problem response (RFC 9457) with a stable code. */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	public record FieldError(String field, String message) {
	}

	@ExceptionHandler
	ResponseEntity<Object> handleApi(ApiException exception) {
		ProblemDetail problem = problem(exception.getCode(), exception.getMessage());
		exception.getDetails().forEach(problem::setProperty);
		return respond(problem);
	}

	@ExceptionHandler
	ResponseEntity<Object> handleNotLoggedIn(AuthenticationException exception) {
		return respond(problem(ErrorCode.NOT_AUTHENTICATED, "Log in to continue."));
	}

	@ExceptionHandler
	ResponseEntity<Object> handleForbidden(AccessDeniedException exception) {
		if (CurrentUser.get().mustChangePassword()) {
			return respond(problem(ErrorCode.PASSWORD_CHANGE_REQUIRED, "Choose a new password to continue."));
		}
		return respond(problem(ErrorCode.FORBIDDEN, "Only an admin can do this."));
	}

	@ExceptionHandler
	ResponseEntity<Object> handleStale(OptimisticLockingFailureException exception) {
		return respond(problem(ErrorCode.STALE_DATA, StaleDataException.MESSAGE));
	}

	/** Services check for duplicates first, so this happens only when two requests arrive together. */
	@ExceptionHandler
	ResponseEntity<Object> handleIntegrity(DataIntegrityViolationException exception) {
		if (exception.getCause() instanceof org.hibernate.exception.ConstraintViolationException violation
				&& violation.getKind() == ConstraintKind.UNIQUE) {
			return respond(problem(ErrorCode.CONCURRENT_UPDATE,
					"Someone else saved the same thing at the same moment. Please try again."));
		}
		return respond(internal(exception));
	}

	@ExceptionHandler
	ResponseEntity<Object> handleLock(PessimisticLockingFailureException exception) {
		log.warn("Lock timeout or deadlock: {}", exception.getMessage());
		return respond(
				problem(ErrorCode.CONCURRENT_UPDATE, "Another till is using the same record. Please try again."));
	}

	@ExceptionHandler
	ResponseEntity<Object> handleConstraint(ConstraintViolationException exception) {
		return respond(validation(exception.getConstraintViolations()
			.stream()
			.map(violation -> new FieldError(violation.getPropertyPath().toString(), violation.getMessage()))
			.toList()));
	}

	@ExceptionHandler
	ResponseEntity<Object> handleUpload(MultipartException exception) {
		return respond(problem(ErrorCode.VALIDATION_FAILED, "The file did not arrive complete. Please try again."));
	}

	@ExceptionHandler
	ResponseEntity<Object> handleUnexpected(Exception exception) {
		return respond(internal(exception));
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return respond(validation(exception.getBindingResult()
			.getFieldErrors()
			.stream()
			.map(error -> new FieldError(error.getField(), error.getDefaultMessage()))
			.toList()));
	}

	@Override
	protected ResponseEntity<Object> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException exception,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return respond(validation(List.of(new FieldError("image", "This file is too large. Use one of up to 2 MB."))));
	}

	/** Errors raised by Spring itself, such as unreadable JSON or an unknown address. */
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		if (status.is5xxServerError()) {
			return respond(internal(exception));
		}
		ProblemDetail problem = body instanceof ProblemDetail detail ? detail : ProblemDetail.forStatus(status);
		ErrorCode code = switch (status.value()) {
			case 400 -> ErrorCode.VALIDATION_FAILED;
			case 404 -> ErrorCode.NOT_FOUND;
			default -> ErrorCode.REQUEST_NOT_SUPPORTED;
		};
		problem.setProperty("code", code);
		return super.handleExceptionInternal(exception, problem, headers, status, request);
	}

	private static ProblemDetail internal(Exception exception) {
		String reference = UUID.randomUUID().toString();
		log.error("Unexpected error, reference {}", reference, exception);
		ProblemDetail problem = problem(ErrorCode.INTERNAL_ERROR,
				"Something went wrong. If it happens again, report this reference number.");
		problem.setProperty("reference", reference);
		return problem;
	}

	private static ProblemDetail validation(List<FieldError> errors) {
		ProblemDetail problem = problem(ErrorCode.VALIDATION_FAILED, "Some details are missing or not valid.");
		problem.setProperty("errors", errors);
		return problem;
	}

	private static ProblemDetail problem(ErrorCode code, String detail) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.status(), detail);
		problem.setProperty("code", code);
		return problem;
	}

	private static ResponseEntity<Object> respond(ProblemDetail problem) {
		return ResponseEntity.status(problem.getStatus()).body(problem);
	}

}

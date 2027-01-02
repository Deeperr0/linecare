package com.linecare.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Turns every problem into the right status and a short JSON answer without internals. */
@RestControllerAdvice
class ApiErrors extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(ApiErrors.class);

	@ExceptionHandler
	ResponseEntity<ProblemDetail> refused(ApiException e) {
		if (e.status().is5xxServerError()) {
			log.error("Request failed: {}", e.code(), e);
		}
		ProblemDetail body = ProblemDetail.forStatusAndDetail(e.status(), e.getMessage());
		body.setProperty("code", e.code());
		return ResponseEntity.status(e.status()).body(body);
	}

	/** Last resort. The details go to the log, never to the caller. */
	@ExceptionHandler
	ResponseEntity<ProblemDetail> unexpected(Exception e) {
		log.error("Unexpected error", e);
		ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
				"Something failed on the server. Try again.");
		body.setProperty("code", "server_error");
		return ResponseEntity.internalServerError().body(body);
	}

	/** Spring's own 4xx errors: unreadable JSON, missing fields, wrong method and so on. */
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception e, Object ignored, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		ProblemDetail body = ProblemDetail.forStatusAndDetail(status, "The request is not valid.");
		body.setProperty("code", "invalid_request");
		return ResponseEntity.status(status).headers(headers).body(body);
	}
}

package com.linecare.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Gives every request an ID. It is in each log line and in the answer, so a problem someone
 * reports can be found in the logs. Logs the path but never headers, tokens or bodies.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class RequestIdFilter extends OncePerRequestFilter {

	private static final Logger log = LoggerFactory.getLogger(RequestIdFilter.class);

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String id = UUID.randomUUID().toString();
		long start = System.nanoTime();
		MDC.put("requestId", id);
		response.setHeader("X-Request-Id", id);
		try {
			chain.doFilter(request, response);
		}
		finally {
			String path = request.getRequestURI();
			if (path.startsWith("/api/") || path.startsWith("/internal/")) {
				log.info("{} {} {} {}ms", request.getMethod(), path, response.getStatus(),
						(System.nanoTime() - start) / 1_000_000);
			}
			MDC.remove("requestId");
		}
	}
}

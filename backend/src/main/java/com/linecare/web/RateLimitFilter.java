package com.linecare.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Limits how often one account can call the API per minute. It counts the verified user, not an
 * IP address from a header that a caller could invent. Each running copy of the app counts alone.
 */
public class RateLimitFilter extends OncePerRequestFilter {

	private record Window(long minute, Map<String, AtomicInteger> counts) {
	}

	private final int perMinute;
	private final Clock clock;
	private volatile Window window = new Window(-1, Map.of());

	public RateLimitFilter(int perMinute, Clock clock) {
		this.perMinute = perMinute;
		this.clock = clock;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Authentication user = SecurityContextHolder.getContext().getAuthentication();
		if (user != null && countFor(user.getName()) > perMinute) {
			response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
			response.setHeader("Retry-After", "60");
			return;
		}
		chain.doFilter(request, response);
	}

	private int countFor(String user) {
		long minute = clock.millis() / 60_000;
		Window current = window;
		if (current.minute() != minute) {
			synchronized (this) {
				if (window.minute() != minute) {
					window = new Window(minute, new ConcurrentHashMap<>());
				}
				current = window;
			}
		}
		return current.counts().computeIfAbsent(user, key -> new AtomicInteger()).incrementAndGet();
	}
}

package com.linecare.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.linecare.TestClock;
import com.linecare.web.RateLimitFilter;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class RateLimitFilterTest {

	private final TestClock clock = new TestClock();
	private final RateLimitFilter filter = new RateLimitFilter(3, clock);

	@AfterEach
	void signOut() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void stopsOneUserAndNotTheOthersUntilTheNextMinute() throws Exception {
		clock.forward(Duration.ofMillis(60_000 - clock.millis() % 60_000));
		for (int i = 0; i < 3; i++) {
			assertThat(call("a")).isEqualTo(200);
		}
		assertThat(call("a")).isEqualTo(429);
		assertThat(call("b")).isEqualTo(200);

		clock.forward(Duration.ofMinutes(1));
		assertThat(call("a")).isEqualTo(200);
	}

	private int call(String user) throws Exception {
		SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(user, null));
		var response = new MockHttpServletResponse();
		filter.doFilter(new MockHttpServletRequest("GET", "/api/stops"), response, new MockFilterChain());
		return response.getStatus();
	}
}

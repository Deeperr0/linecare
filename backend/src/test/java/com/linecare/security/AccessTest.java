package com.linecare.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.linecare.ApiTest;
import com.linecare.TestTokens;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class AccessTest extends ApiTest {

	private static final String ID = "00000000-0000-4000-8000-000000000000";

	static Stream<Arguments> everyEndpoint() {
		return Stream.of(
				Arguments.of("PUT", "/api/stops/" + ID, Set.of("operator")),
				Arguments.of("GET", "/api/lines/FILLING_1/current-stop", Set.of("operator")),
				Arguments.of("GET", "/api/stops", Set.of("engineer", "viewer")),
				Arguments.of("GET", "/api/causes/top", Set.of("engineer", "viewer")),
				Arguments.of("GET", "/api/timeline", Set.of("engineer", "viewer")),
				Arguments.of("GET", "/api/lines/open-stops", Set.of("engineer", "viewer")),
				Arguments.of("GET", "/api/follow-ups", Set.of("engineer", "viewer")),
				Arguments.of("GET", "/api/follow-ups/" + ID + "/impact", Set.of("engineer", "viewer")),
				Arguments.of("POST", "/api/stops/" + ID + "/reason-corrections", Set.of("engineer")),
				Arguments.of("GET", "/api/stops/" + ID + "/match-candidates", Set.of("engineer")),
				Arguments.of("POST", "/api/stops/" + ID + "/match", Set.of("engineer")),
				Arguments.of("PUT", "/api/follow-ups/" + ID, Set.of("engineer")),
				Arguments.of("POST", "/api/follow-ups/" + ID + "/close", Set.of("engineer")),
				Arguments.of("POST", "/api/demo-line/ticks", Set.of("engineer")));
	}

	@ParameterizedTest(name = "{0} {1}")
	@MethodSource("everyEndpoint")
	void onlyTheListedRolesGetIn(String method, String path, Set<String> allowed) {
		assertThat(send(method, path, null, null).status()).as("no token").isEqualTo(401);
		for (String role : List.of("operator", "engineer", "viewer")) {
			int status = send(method, path, TestTokens.user("someone", role), null).status();
			if (allowed.contains(role)) {
				assertThat(status).as(role).isNotIn(401, 403).isLessThan(500);
			}
			else {
				assertThat(status).as(role).isEqualTo(403);
			}
		}
	}

	@Test
	void aSignedInUserWithoutAKnownRoleMayDoNothing() {
		for (Object role : new Object[] { null, "", "admin", "ENGINEER", List.of("engineer"), Map.of("a", "b"), 7 }) {
			String token = TestTokens.firebase("someone", null, claims -> claims.claim("role", role));
			assertThat(get("/api/stops", token).status()).as("role " + role).isEqualTo(403);
		}
	}

	@Test
	void badTokensAreRefusedWith401() {
		Map<String, String> tokens = Map.of(
				"not a token", "hello",
				"signed by someone else", TestTokens.forged("x", "engineer"),
				"expired", TestTokens.firebase("x", "engineer",
						claims -> claims.expirationTime(Date.from(Instant.now().minusSeconds(3600)))),
				"without expiry", TestTokens.firebase("x", "engineer", claims -> claims.expirationTime(null)),
				"for another app", TestTokens.firebase("x", "engineer", claims -> claims.audience("other")),
				"for us and another app", TestTokens.firebase("x", "engineer",
						claims -> claims.audience(List.of("demo-linecare", "other"))),
				"from another project", TestTokens.firebase("x", "engineer",
						claims -> claims.issuer("https://securetoken.google.com/other")),
				"without a user", TestTokens.firebase(null, "engineer", claims -> { }),
				"from Pub/Sub", TestTokens.push(claims -> { }),
				"unsigned", "eyJhbGciOiJub25lIn0.eyJzdWIiOiJ4Iiwicm9sZSI6ImVuZ2luZWVyIn0.");
		tokens.forEach((name, token) -> assertThat(get("/api/stops", token).status()).as(name).isEqualTo(401));
	}

	@ParameterizedTest
	@ValueSource(strings = { "/api/unknown", "/actuator/env", "/actuator", "/internal/machine-events", "/application.properties" })
	void everythingElseIsClosed(String path) {
		assertThat(get(path, null).status()).isIn(401, 403);
		assertThat(get(path, ENGINEER).status()).isIn(401, 403);
	}

	@Test
	void theInternalEndpointRefusesPeopleAndOtherMethods() {
		assertThat(post("/internal/machine-events", ENGINEER, "{}").status()).isEqualTo(401);
		assertThat(get("/internal/machine-events", TestTokens.push(claims -> { })).status()).isEqualTo(403);
	}

	@Test
	void thePageHasSecurityHeaders() {
		var headers = get("/", null).headers();

		assertThat(headers.firstValue("Content-Security-Policy").orElse("")).contains("default-src 'self'",
				"frame-ancestors 'none'");
		assertThat(headers.firstValue("X-Content-Type-Options")).contains("nosniff");
		assertThat(headers.firstValue("X-Request-Id")).isPresent();
		assertThat(get("/api/stops", VIEWER).headers().firstValue("Cache-Control").orElse("")).contains("no-store");
	}
}

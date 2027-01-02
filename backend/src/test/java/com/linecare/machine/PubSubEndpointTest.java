package com.linecare.machine;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.cloud.pubsub.v1.Publisher;
import com.linecare.ApiTest;
import com.linecare.TestTokens;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** What Pub/Sub sends, and what somebody pretending to be Pub/Sub could send. */
@TestPropertySource(properties = {
		"linecare.machine-events.delivery=pubsub",
		"linecare.machine-events.topic=machine-events",
		"linecare.machine-events.push-audience=" + TestTokens.PUSH_AUDIENCE,
		"linecare.machine-events.push-service-account=" + TestTokens.PUSH_ACCOUNT })
class PubSubEndpointTest extends ApiTest {

	private static final String PATH = "/internal/machine-events";

	@MockitoBean
	private Publisher publisher;

	@Test
	void acceptsAMessageAndItsRepeat() {
		String message = envelope("""
				{"machineStopId":"%s","line":"FILLING_1","type":"STOPPED","at":"%s"}""".formatted(newId(), minutesAgo(2)));
		String token = TestTokens.push(claims -> { });

		assertThat(post(PATH, token, message).status()).isEqualTo(204);
		assertThat(post(PATH, token, message).status()).isEqualTo(204);
		assertThat(get("/api/lines/FILLING_1/current-stop", OPERATOR).body().get("machineStopId").isNull()).isFalse();
	}

	@Test
	void refusesOtherCallers() {
		assertThat(post(PATH, null, "{}").status()).isEqualTo(401);
		assertThat(post(PATH, ENGINEER, "{}").status()).isEqualTo(401);
		assertThat(post(PATH, TestTokens.push(c -> c.audience("https://other.test")), "{}").status()).isEqualTo(401);
		assertThat(post(PATH, TestTokens.push(c -> c.claim("email", "me@evil.test")), "{}").status()).isEqualTo(401);
		assertThat(post(PATH, TestTokens.push(c -> c.claim("email_verified", "true")), "{}").status()).isEqualTo(401);
		assertThat(post(PATH, TestTokens.push(c -> c.expirationTime(null)), "{}").status()).isEqualTo(401);
	}

	@Test
	void refusesBrokenMessagesWithoutCrashing() {
		String token = TestTokens.push(claims -> { });
		for (String body : new String[] { "{}", "[]", "null", "{\"message\":null}", "{\"message\":{\"data\":7}}",
				"{\"message\":{\"data\":\"***\"}}", envelope("not json"), envelope("null"), envelope("{}"),
				envelope("{\"machineStopId\":\"x\",\"line\":\"FILLING_1\",\"type\":\"STOPPED\",\"at\":\"2027-01-01T10:00:00Z\"}") }) {
			assertThat(post(PATH, token, body).status()).as(body).isEqualTo(400);
		}
	}

	private static String envelope(String data) {
		return "{\"message\":{\"data\":\"%s\",\"messageId\":\"1\"},\"subscription\":\"s\"}"
				.formatted(Base64.getEncoder().encodeToString(data.getBytes()));
	}
}

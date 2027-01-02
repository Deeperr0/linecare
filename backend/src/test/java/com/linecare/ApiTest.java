package com.linecare;

import com.linecare.store.Store;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Starts the real app on a free port, with an empty Firestore emulator before every test. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "linecare.requests-per-minute=100000")
@Import(TestTokens.class)
public abstract class ApiTest {

	protected static final String OPERATOR = TestTokens.user("operator-1", "operator");
	protected static final String OTHER_OPERATOR = TestTokens.user("operator-2", "operator");
	protected static final String ENGINEER = TestTokens.user("engineer-1", "engineer");
	protected static final String VIEWER = TestTokens.user("viewer-1", "viewer");

	private static final HttpClient HTTP = HttpClient.newHttpClient();
	private static final JsonMapper JSON = new JsonMapper();

	@LocalServerPort
	private int port;

	@Autowired
	protected TestClock clock;

	@Autowired
	protected Store store;

	public record Answer(int status, JsonNode body, java.net.http.HttpHeaders headers) {

		public String code() {
			return body.path("code").asString();
		}
	}

	@BeforeEach
	void emptyDatabase() throws Exception {
		clock.reset();
		String host = System.getenv("FIRESTORE_EMULATOR_HOST");
		var request = HttpRequest.newBuilder(URI.create("http://" + host
				+ "/emulator/v1/projects/demo-linecare/databases/(default)/documents")).DELETE().build();
		try {
			HTTP.send(request, HttpResponse.BodyHandlers.discarding());
		}
		catch (java.net.ConnectException e) {
			throw new IllegalStateException("The Firestore emulator isn't running. Use scripts/test.sh", e);
		}
	}

	protected Answer get(String path, String token) {
		return send("GET", path, token, null);
	}

	protected Answer put(String path, String token, String body) {
		return send("PUT", path, token, body);
	}

	protected Answer post(String path, String token, String body) {
		return send("POST", path, token, body);
	}

	protected Answer send(String method, String path, String token, String body) {
		var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
				.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
						: HttpRequest.BodyPublishers.ofString(body))
				.header("Content-Type", "application/json");
		if (token != null) {
			request.header("Authorization", "Bearer " + token);
		}
		try {
			var response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
			boolean isJson = response.headers().firstValue("Content-Type").orElse("").contains("json");
			return new Answer(response.statusCode(),
					isJson ? JSON.readTree(response.body()) : JSON.createObjectNode(), response.headers());
		}
		catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	protected static String newId() {
		return UUID.randomUUID().toString();
	}

	protected Instant minutesAgo(long minutes) {
		return clock.instant().minus(minutes, ChronoUnit.MINUTES).truncatedTo(ChronoUnit.MILLIS);
	}

	protected static String stopJson(Instant start, Instant end, String reason) {
		return stopJson("FILLING_1", start, end, reason, null);
	}

	protected static String stopJson(String line, Instant start, Instant end, String reason, String machineStopId) {
		return """
				{"line":"%s","startedAt":"%s","endedAt":"%s","reason":"%s","machineStopId":%s}"""
				.formatted(line, start, end, reason, machineStopId == null ? "null" : '"' + machineStopId + '"');
	}
}

package com.linecare.stops;

import static org.assertj.core.api.Assertions.assertThat;

import com.linecare.ApiTest;
import com.linecare.store.Store;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CorrectionTest extends ApiTest {

	private String path;
	private String id;

	@BeforeEach
	void aSavedStop() {
		id = newId();
		path = "/api/stops/" + id;
		put(path, OPERATOR, stopJson(minutesAgo(20), minutesAgo(10), "OTHER"));
	}

	@Test
	void keepsTheOriginalReasonAndWhoChangedIt() {
		Answer answer = correct("OTHER", "SENSOR_FAULT");

		assertThat(answer.status()).isEqualTo(200);
		assertThat(answer.body().get("originalReason").asString()).isEqualTo("OTHER");
		assertThat(answer.body().get("reason").asString()).isEqualTo("SENSOR_FAULT");
		var history = Store.await(store.db().collection("stops").document(id).collection("corrections").get());
		assertThat(history.getDocuments()).singleElement().satisfies(entry -> {
			assertThat(entry.getString("oldReason")).isEqualTo("OTHER");
			assertThat(entry.getString("newReason")).isEqualTo("SENSOR_FAULT");
			assertThat(entry.getString("byUid")).isEqualTo("engineer-1");
		});
	}

	@Test
	void ofTwoEngineersAtOnceOnlyOneWins() {
		var statuses = Stream.of("SENSOR_FAULT", "MATERIAL_JAM").parallel()
				.map(reason -> correct("OTHER", reason).status()).toList();

		assertThat(statuses).containsExactlyInAnyOrder(200, 409);
		var history = Store.await(store.db().collection("stops").document(id).collection("corrections").get());
		assertThat(history.size()).isEqualTo(1);
	}

	@Test
	void refusesUselessAndImpossibleCorrections() {
		assertThat(correct("OTHER", "OTHER").status()).isEqualTo(400);
		assertThat(correct("CLEANING", "OTHER").code()).isEqualTo("reason_changed");
		assertThat(correct("OTHER", "NOPE").status()).isEqualTo(400);
		assertThat(post("/api/stops/" + newId() + "/reason-corrections", ENGINEER,
				"{\"oldReason\":\"OTHER\",\"newReason\":\"CLEANING\"}").status()).isEqualTo(404);
	}

	private Answer correct(String from, String to) {
		return post(path + "/reason-corrections", ENGINEER,
				"{\"oldReason\":\"%s\",\"newReason\":\"%s\"}".formatted(from, to));
	}
}

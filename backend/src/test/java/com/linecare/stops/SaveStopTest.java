package com.linecare.stops;

import static org.assertj.core.api.Assertions.assertThat;

import com.linecare.ApiTest;
import java.time.Instant;
import java.util.Collections;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SaveStopTest extends ApiTest {

	@Test
	void theSameRequestTwiceSavesOneStop() {
		String path = "/api/stops/" + newId();
		String body = stopJson(minutesAgo(20), minutesAgo(10), "CLEANING");

		Answer first = put(path, OPERATOR, body);
		Answer second = put(path, OPERATOR, body);

		assertThat(first.status()).isEqualTo(201);
		assertThat(second.status()).isEqualTo(200);
		assertThat(second.body()).isEqualTo(first.body());
		assertThat(get("/api/stops", VIEWER).body().get("stops")).hasSize(1);
	}

	@Test
	void manyRequestsAtOnceStillSaveOneStop() {
		String path = "/api/stops/" + newId();
		String body = stopJson(minutesAgo(20), minutesAgo(10), "CLEANING");

		var statuses = IntStream.range(0, 8).parallel().mapToObj(i -> put(path, OPERATOR, body).status()).toList();

		// A 503 would be fine for the tablet, which tries again. A second 201 would not.
		assertThat(Collections.frequency(statuses, 201)).isEqualTo(1);
		assertThat(statuses).allMatch(status -> status == 200 || status == 201);
		assertThat(get("/api/stops", VIEWER).body().get("stops")).hasSize(1);
	}

	@Test
	void theSameIdWithOtherDataOrFromAnotherOperatorIsRefused() {
		String path = "/api/stops/" + newId();
		Instant start = minutesAgo(20);
		Instant end = minutesAgo(10);
		put(path, OPERATOR, stopJson(start, end, "CLEANING"));

		assertThat(put(path, OPERATOR, stopJson(start, end, "OTHER")).status()).isEqualTo(409);
		Answer stranger = put(path, OTHER_OPERATOR, stopJson(start, end, "CLEANING"));
		assertThat(stranger.status()).isEqualTo(409);
		assertThat(stranger.code()).isEqualTo("different_stop");
		assertThat(stranger.body().has("operator")).isFalse();
	}

	@Test
	void aRepeatAfterACorrectionIsStillARepeat() {
		String path = "/api/stops/" + newId();
		String body = stopJson(minutesAgo(20), minutesAgo(10), "CLEANING");
		put(path, OPERATOR, body);
		post(path + "/reason-corrections", ENGINEER, "{\"oldReason\":\"CLEANING\",\"newReason\":\"OTHER\"}");

		Answer repeat = put(path, OPERATOR, body);

		assertThat(repeat.status()).isEqualTo(200);
		assertThat(repeat.body().get("reason").asString()).isEqualTo("OTHER");
	}

	@Test
	void impossibleTimesAreRefused() {
		assertThat(code(minutesAgo(10), minutesAgo(20))).isEqualTo("end_before_start");
		assertThat(code(minutesAgo(10), minutesAgo(10))).isEqualTo("end_before_start");
		assertThat(code(minutesAgo(10), minutesAgo(-10))).isEqualTo("in_the_future");
		assertThat(code(minutesAgo(13 * 60), minutesAgo(1))).isEqualTo("too_long");
		assertThat(code(minutesAgo(31 * 24 * 60), minutesAgo(31 * 24 * 60 - 5))).isEqualTo("too_old");
	}

	private String code(Instant start, Instant end) {
		Answer answer = put("/api/stops/" + newId(), OPERATOR, stopJson(start, end, "OTHER"));
		assertThat(answer.status()).isEqualTo(400);
		return answer.code();
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"", "null", "[]", "{}", "{", "\"text\"",
			"{'line':'NOPE','startedAt':'S','endedAt':'E','reason':'OTHER'}",
			"{'line':'filling_1','startedAt':'S','endedAt':'E','reason':'OTHER'}",
			"{'line':0,'startedAt':'S','endedAt':'E','reason':'OTHER'}",
			"{'line':'FILLING_1','startedAt':'S','endedAt':'E','reason':''}",
			"{'line':'FILLING_1','startedAt':'S','endedAt':'E','reason':null}",
			"{'line':'FILLING_1','startedAt':'S','endedAt':'E'}",
			"{'line':'FILLING_1','startedAt':1767500000,'endedAt':'E','reason':'OTHER'}",
			"{'line':'FILLING_1','startedAt':'yesterday','endedAt':'E','reason':'OTHER'}",
			"{'line':'FILLING_1','startedAt':{},'endedAt':'E','reason':'OTHER'}",
			"{'line':'FILLING_1','startedAt':'S','endedAt':'E','reason':'OTHER','machineStopId':'../x'}",
			"{'line':'FILLING_1','startedAt':'S','endedAt':'E','reason':'OTHER','operator':'Boss'}" })
	void brokenRequestsGet400(String template) {
		String body = template.replace('\'', '"').replace("\"S\"", '"' + minutesAgo(9).toString() + '"')
				.replace("\"E\"", '"' + minutesAgo(5).toString() + '"');
		assertThat(put("/api/stops/" + newId(), OPERATOR, body).status()).isEqualTo(400);
	}

	@Test
	void brokenIdsParametersAndHugeBodiesAreRefused() {
		String body = stopJson(minutesAgo(9), minutesAgo(5), "OTHER");
		assertThat(put("/api/stops/my-stop", OPERATOR, body).status()).isEqualTo(400);
		assertThat(put("/api/stops/" + newId().toUpperCase() + "A", OPERATOR, body).status()).isEqualTo(400);
		assertThat(put("/api/stops/" + newId(), OPERATOR, body + " ".repeat(20_000)).status()).isEqualTo(413);
		for (String query : new String[] { "days=0", "days=-1", "days=32", "days=9999999999", "days=x", "line=NOPE" }) {
			assertThat(get("/api/stops?" + query, VIEWER).status()).as(query).isEqualTo(400);
		}
		assertThat(get("/api/lines/NOPE/current-stop", OPERATOR).status()).isEqualTo(400);
	}
}

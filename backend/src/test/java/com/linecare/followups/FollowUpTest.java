package com.linecare.followups;

import static org.assertj.core.api.Assertions.assertThat;

import com.linecare.ApiTest;
import com.linecare.catalog.Line;
import com.linecare.catalog.Reason;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class FollowUpTest extends ApiTest {

	@Test
	void canBeAssignedChangedAndClosed() {
		String path = "/api/follow-ups/" + newId();

		assertThat(put(path, ENGINEER, json("CLEANING", "Mara", 3)).status()).isEqualTo(201);
		assertThat(put(path, ENGINEER, json("CLEANING", "Mara", 3)).status()).isEqualTo(200);
		assertThat(put(path, ENGINEER, json("CLEANING", " Jonas ", 4)).body().get("assignee").asString())
				.isEqualTo("Jonas");
		assertThat(put(path, ENGINEER, json("OTHER", "Jonas", 4)).status()).isEqualTo(409);

		String closedAt = post(path + "/close", ENGINEER, null).body().get("closedAt").asString();
		clock.forward(Duration.ofMinutes(5));
		assertThat(post(path + "/close", ENGINEER, null).body().get("closedAt").asString()).isEqualTo(closedAt);
		assertThat(put(path, ENGINEER, json("CLEANING", "Mara", 5)).code()).isEqualTo("already_closed");
		assertThat(get("/api/follow-ups", VIEWER).body()).hasSize(1);
	}

	@Test
	void refusesBadInput() {
		String path = "/api/follow-ups/" + newId();
		assertThat(put(path, ENGINEER, json("CLEANING", "  ", 3)).status()).isEqualTo(400);
		assertThat(put(path, ENGINEER, json("CLEANING", "x".repeat(81), 3)).status()).isEqualTo(400);
		assertThat(put(path, ENGINEER, json("CLEANING", "a\\u0000b", 3)).status()).isEqualTo(400);
		assertThat(put(path, ENGINEER, json("CLEANING", "Mara", -1)).code()).isEqualTo("bad_due_date");
		assertThat(put(path, ENGINEER, json("CLEANING", "Mara", 400)).code()).isEqualTo("bad_due_date");
		assertThat(put(path, ENGINEER, json("CLEANING", "Mara\",\"closedBy\":\"me", 3)).status()).isEqualTo(400);
		assertThat(post(path + "/close", ENGINEER, null).status()).isEqualTo(404);
		assertThat(get(path + "/impact", VIEWER).status()).isEqualTo(404);
	}

	@Test
	void comparesSevenDaysBeforeAndAfterButOnlyWhenTheyHavePassed() {
		save(3, 30, "CLEANING");
		save(3, 10, "OTHER");
		String path = "/api/follow-ups/" + newId();
		put(path, ENGINEER, json("CLEANING", "Mara", 3));
		assertThat(get(path + "/impact", VIEWER).code()).isEqualTo("still_open");
		post(path + "/close", ENGINEER, null);

		var early = get(path + "/impact", VIEWER).body();
		assertThat(early.get("minutesBefore").asInt()).isEqualTo(30);
		assertThat(early.get("minutesAfter").isNull()).isTrue();

		clock.forward(Duration.ofDays(8));
		save(4, 12, "CLEANING");
		var later = get(path + "/impact", VIEWER).body();
		assertThat(later.get("minutesBefore").asInt()).isEqualTo(30);
		assertThat(later.get("minutesAfter").asInt()).isEqualTo(12);
	}

	@Test
	void theBigQueryQueryPicksTheNewestVersionAndHasACostLimit() {
		var query = BigQueryLostTime.query("my-project.linecare.stop_versions", Line.FILLING_1, Reason.CLEANING,
				LocalDate.parse("2027-01-04"), LocalDate.parse("2027-01-10"));

		assertThat(query.getMaximumBytesBilled()).isEqualTo(100L * 1024 * 1024);
		assertThat(query.getNamedParameters()).containsOnlyKeys("line", "reason", "first", "last");
		// The version is chosen inside, the reason is filtered outside.
		assertThat(query.getQuery().indexOf("ROW_NUMBER")).isLessThan(query.getQuery().indexOf("@reason"));
	}

	private void save(int daysAgo, int minutes, String reason) {
		long start = daysAgo * 24L * 60;
		assertThat(put("/api/stops/" + newId(), OPERATOR,
				stopJson(minutesAgo(start), minutesAgo(start - minutes), reason)).status()).isEqualTo(201);
	}

	private String json(String reason, String assignee, int dueInDays) {
		return """
				{"line":"FILLING_1","reason":"%s","assignee":"%s","dueDate":"%s"}""".formatted(reason, assignee,
				LocalDate.ofInstant(clock.instant(), ZoneId.of("Europe/Berlin")).plusDays(dueInDays));
	}
}

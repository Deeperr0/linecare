package com.linecare.stops;

import static org.assertj.core.api.Assertions.assertThat;

import com.linecare.ApiTest;
import com.linecare.catalog.Line;
import com.linecare.machine.MachineEvent;
import com.linecare.machine.MachineEvent.Type;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

class TimelineTest extends ApiTest {

	@Autowired
	private MachineStopService machine;

	@Test
	void showsEachStopOnceWithTheMachinesTimesAndNoNames() {
		String matched = newId();
		signal(matched, Line.FILLING_1, Type.STOPPED, 60);
		signal(matched, Line.FILLING_1, Type.RUNNING, 50);
		put("/api/stops/" + newId(), OPERATOR, stopJson(minutesAgo(59), minutesAgo(49), "CLEANING"));
		String onlyMachine = newId();
		signal(onlyMachine, Line.PACKING_1, Type.STOPPED, 30);
		signal(onlyMachine, Line.PACKING_1, Type.RUNNING, 20);

		JsonNode stops = get("/api/timeline", VIEWER).body().get("stops");

		assertThat(stops).hasSize(2);
		JsonNode first = stops.get(0);
		assertThat(first.get("reason").asString()).isEqualTo("CLEANING");
		assertThat(Duration.between(Instant.parse(first.get("startedAt").asString()),
				Instant.parse(first.get("endedAt").asString()))).isCloseTo(Duration.ofMinutes(10), Duration.ofSeconds(5));
		assertThat(stops.get(1).get("reason").isNull()).isTrue();
		assertThat(stops.toString()).doesNotContain("operator");
	}

	@Test
	void goesBackTwoWeeks() {
		put("/api/stops/" + newId(), OPERATOR, stopJson(minutesAgo(20), minutesAgo(10), "CLEANING"));
		clock.forward(Duration.ofDays(12));
		assertThat(get("/api/timeline", ENGINEER).body().get("stops")).hasSize(1);
		clock.forward(Duration.ofDays(3));
		assertThat(get("/api/timeline", ENGINEER).body().get("stops")).isEmpty();
	}

	@Test
	void listsOnlyLinesThatStandStillNow() {
		signal(newId(), Line.FILLING_1, Type.STOPPED, 40);
		String newest = newId();
		signal(newest, Line.FILLING_1, Type.STOPPED, 5);
		String over = newId();
		signal(over, Line.PACKING_1, Type.STOPPED, 9);
		signal(over, Line.PACKING_1, Type.RUNNING, 3);

		JsonNode open = get("/api/lines/open-stops", VIEWER).body();

		assertThat(open).hasSize(1);
		assertThat(open.get(0).get("line").asString()).isEqualTo("FILLING_1");
		assertThat(Instant.parse(open.get(0).get("startedAt").asString())).isAfter(minutesAgo(6));
	}

	private void signal(String id, Line line, Type type, long minutesAgo) {
		machine.record(new MachineEvent(id, line, type, minutesAgo(minutesAgo)));
	}
}

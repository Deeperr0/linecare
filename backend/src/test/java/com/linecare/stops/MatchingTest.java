package com.linecare.stops;

import static org.assertj.core.api.Assertions.assertThat;

import com.linecare.ApiTest;
import com.linecare.catalog.Line;
import com.linecare.machine.MachineEvent;
import com.linecare.machine.MachineEvent.Type;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

class MatchingTest extends ApiTest {

	@Autowired
	private MachineStopService machine;

	@Test
	void countsAMatchedPairOnceWithTheMachinesTimes() {
		String machineStop = machineStop(30, 20);
		operatorStop(28, 15, machineStop);

		JsonNode stop = onlyStop();
		assertThat(stop.get("match").asString()).isEqualTo("MATCHED");
		JsonNode causes = causes();
		assertThat(causes).hasSize(1);
		assertThat(causes.get(0).get("minutes").asInt()).isEqualTo(10);
		assertThat(causes.get(0).get("reason").asString()).isEqualTo("CLEANING");
	}

	@Test
	void matchesByTimeWhicheverArrivesFirst() {
		machineStop(30, 20);
		operatorStop(28, 15, null);
		assertThat(onlyStop().get("match").asString()).isEqualTo("MATCHED");
	}

	@Test
	void matchesByTimeWhenTheOperatorIsFirst() {
		operatorStop(28, 15, null);
		assertThat(onlyStop().get("match").asString()).isEqualTo("UNMATCHED");
		machineStop(30, 20);
		assertThat(onlyStop().get("match").asString()).isEqualTo("MATCHED");
		assertThat(causes().get(0).get("minutes").asInt()).isEqualTo(10);
	}

	@Test
	void waitsForTheEndOfAKnownMachineStop() {
		String id = newId();
		signal(id, Type.STOPPED, minutesAgo(30));
		operatorStop(28, 15, id);
		assertThat(onlyStop().get("match").asString()).isEqualTo("UNMATCHED");
		signal(id, Type.RUNNING, minutesAgo(20));
		assertThat(onlyStop().get("match").asString()).isEqualTo("MATCHED");
	}

	@Test
	void repeatedAndSwappedSignalsGiveTheSameResult() {
		String id = newId();
		Instant start = minutesAgo(30);
		Instant end = minutesAgo(20);

		signal(id, Type.RUNNING, end);
		signal(id, Type.RUNNING, end);
		assertThat(get("/api/lines/FILLING_1/current-stop", OPERATOR).body().get("machineStopId").isNull()).isTrue();
		signal(id, Type.STOPPED, start);
		signal(id, Type.STOPPED, start);
		signal(id, Type.STOPPED, minutesAgo(25));

		JsonNode causes = causes();
		assertThat(causes).hasSize(1);
		assertThat(causes.get(0).get("reason").isNull()).isTrue();
		assertThat(causes.get(0).get("minutes").asInt()).isEqualTo(10);
	}

	@Test
	void theTabletSeesAnOpenMachineStop() {
		String id = newId();
		signal(id, Type.STOPPED, minutesAgo(3));

		assertThat(get("/api/lines/FILLING_1/current-stop", OPERATOR).body().get("machineStopId").asString())
				.isEqualTo(id);
		assertThat(get("/api/lines/PACKING_1/current-stop", OPERATOR).body().get("machineStopId").isNull()).isTrue();
	}

	@Test
	void ifSeveralFitAnEngineerChoosesAndNothingIsCountedTwice() {
		String first = machineStop(60, 50);
		String second = machineStop(45, 40);
		String stop = operatorStop(58, 38, null);
		assertThat(onlyStop().get("match").asString()).isEqualTo("NEEDS_CHOICE");
		assertThat(causes()).hasSize(1);
		assertThat(get("/api/stops/" + stop + "/match-candidates", ENGINEER).body()).hasSize(2);

		assertThat(choose(stop, newId()).code()).isEqualTo("does_not_fit");
		assertThat(choose(stop, "anything").status()).isEqualTo(400);
		assertThat(choose(stop, second).status()).isEqualTo(200);
		assertThat(choose(stop, second).status()).as("a repeat").isEqualTo(200);
		assertThat(choose(stop, first).code()).isEqualTo("already_decided");

		// The chosen one counts with the machine's 5 minutes, the other has no reason yet.
		assertThat(causes()).hasSize(2);
		assertThat(causes().get(0).get("minutes").asInt()).isEqualTo(10);
		assertThat(causes().get(1).get("minutes").asInt()).isEqualTo(5);
	}

	@Test
	void theEngineerCanSayThatNoneFits() {
		machineStop(60, 50);
		machineStop(45, 40);
		String stop = operatorStop(58, 38, null);

		assertThat(choose(stop, "none").body().get("match").asString()).isEqualTo("NO_MATCH");
	}

	@Test
	void anotherLineNeverMatches() {
		machineStop(30, 20);
		put("/api/stops/" + newId(), OPERATOR, stopJson("PACKING_1", minutesAgo(30), minutesAgo(20), "OTHER", null));

		assertThat(onlyStop().get("match").asString()).isEqualTo("UNMATCHED");
	}

	private Answer choose(String stop, String machineStop) {
		return post("/api/stops/" + stop + "/match", ENGINEER, "{\"machineStopId\":\"" + machineStop + "\"}");
	}

	private String machineStop(int from, int to) {
		String id = newId();
		signal(id, Type.STOPPED, minutesAgo(from));
		signal(id, Type.RUNNING, minutesAgo(to));
		return id;
	}

	private void signal(String id, Type type, Instant at) {
		machine.record(new MachineEvent(id, Line.FILLING_1, type, at));
	}

	private String operatorStop(int from, int to, String machineStopId) {
		String id = newId();
		assertThat(put("/api/stops/" + id, OPERATOR,
				stopJson("FILLING_1", minutesAgo(from), minutesAgo(to), "CLEANING", machineStopId)).status())
				.isEqualTo(201);
		return id;
	}

	private JsonNode onlyStop() {
		JsonNode stops = get("/api/stops?days=2", VIEWER).body().get("stops");
		assertThat(stops).hasSize(1);
		return stops.get(0);
	}

	private JsonNode causes() {
		return get("/api/causes/top", VIEWER).body().get("causes");
	}
}

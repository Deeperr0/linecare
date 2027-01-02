package com.linecare.demo;

import static org.assertj.core.api.Assertions.assertThat;

import com.linecare.ApiTest;
import com.linecare.machine.MachineEvent.Type;
import java.time.Duration;
import java.time.Instant;
import java.util.Random;
import org.junit.jupiter.api.Test;

class DemoLineTest extends ApiTest {

	private static final Instant START = Instant.parse("2027-01-04T10:00:00Z");

	@Test
	void stopsAndRunsAgainWithTheSameId() {
		var random = new Random(1);
		var stopped = DemoLine.start(START).tick(START.plusSeconds(11), random);
		assertThat(stopped.events()).singleElement().satisfies(e -> assertThat(e.type()).isEqualTo(Type.STOPPED));

		DemoLine line = stopped.next();
		Instant now = START.plusSeconds(11);
		while (line.stopId() != null) {
			now = now.plusSeconds(5);
			var step = line.tick(now, random);
			line = step.next();
			step.events().forEach(event -> {
				assertThat(event.type()).isEqualTo(Type.RUNNING);
				assertThat(event.machineStopId()).isEqualTo(stopped.events().getFirst().machineStopId());
			});
		}
		assertThat(Duration.between(START, now)).isBetween(Duration.ofSeconds(50), Duration.ofSeconds(95));
	}

	@Test
	void aClosedPageEndsTheStopWhenItWasLastSeen() {
		var stopped = DemoLine.start(START).tick(START.plusSeconds(11), new Random(1)).next();
		var seen = stopped.tick(START.plusSeconds(20), new Random(1)).next();

		var back = seen.tick(START.plus(Duration.ofHours(9)), new Random(1));

		assertThat(back.next().stopId()).isNull();
		assertThat(back.events()).singleElement().satisfies(e -> assertThat(e.at()).isEqualTo(START.plusSeconds(20)));
	}

	@Test
	void ticksReachTheTablet() {
		assertThat(post("/api/demo-line/ticks", ENGINEER, null).body().get("stopped").asBoolean()).isFalse();
		clock.forward(Duration.ofSeconds(15));
		assertThat(post("/api/demo-line/ticks", ENGINEER, null).body().get("stopped").asBoolean()).isTrue();
		assertThat(get("/api/lines/FILLING_1/current-stop", OPERATOR).body().get("machineStopId").isNull()).isFalse();
	}
}

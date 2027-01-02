package com.linecare.demo;

import com.linecare.catalog.Line;
import com.linecare.machine.MachineEvent;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.random.RandomGenerator;

/**
 * The invented machine. Given its last state and the time, it says what happens next. It has
 * no timer of its own: it only moves while someone's page asks it to.
 *
 * @param stopId the current stop, or null while the line runs
 * @param since when the current phase began
 * @param changesAt when the next change is due
 */
record DemoLine(String stopId, Instant since, Instant changesAt, Instant lastTick) {

	/** Longer without a tick means that the page was closed. */
	private static final Duration PAUSE = Duration.ofMinutes(1);

	record Step(DemoLine next, List<MachineEvent> events) {
	}

	static DemoLine start(Instant now) {
		return new DemoLine(null, now, now.plusSeconds(10), now);
	}

	Step tick(Instant now, RandomGenerator random) {
		if (!now.isAfter(lastTick)) {
			return new Step(this, List.of());
		}
		if (lastTick.plus(PAUSE).isBefore(now)) {
			// The line didn't stand still all night just because the page was closed.
			Instant end = lastTick.isAfter(since) ? lastTick : since.plusSeconds(1);
			return new Step(start(now), stopId == null ? List.of() : List.of(event(stopId, MachineEvent.Type.RUNNING, end)));
		}
		if (now.isBefore(changesAt)) {
			return new Step(new DemoLine(stopId, since, changesAt, now), List.of());
		}
		if (stopId == null) {
			String id = new UUID(random.nextLong(), random.nextLong()).toString();
			return new Step(new DemoLine(id, now, now.plusSeconds(random.nextInt(45, 76)), now),
					List.of(event(id, MachineEvent.Type.STOPPED, now)));
		}
		return new Step(new DemoLine(null, now, now.plusSeconds(random.nextInt(20, 41)), now),
				List.of(event(stopId, MachineEvent.Type.RUNNING, now)));
	}

	private static MachineEvent event(String id, MachineEvent.Type type, Instant at) {
		return new MachineEvent(id, Line.DEMO, type, at);
	}
}

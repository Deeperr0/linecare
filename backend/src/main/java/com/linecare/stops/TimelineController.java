package com.linecare.stops;

import com.linecare.catalog.Line;
import com.linecare.catalog.Reason;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** What the overview draws. Without names, because nobody needs them there. */
@RestController
class TimelineController {

	/** This week and the one before, to compare them. */
	private static final int DAYS = 14;

	private final CountedStops countedStops;
	private final MachineStopService machineStops;

	TimelineController(CountedStops countedStops, MachineStopService machineStops) {
		this.countedStops = countedStops;
		this.machineStops = machineStops;
	}

	record TimelineStop(String id, Line line, Reason reason, Instant startedAt, Instant endedAt) {
	}

	record Timeline(LocalDate from, LocalDate to, List<TimelineStop> stops, boolean limitReached) {
	}

	record OpenStop(Line line, Instant startedAt) {
	}

	@GetMapping("/api/timeline")
	Timeline timeline() {
		var found = countedStops.lastDays(DAYS);
		return new Timeline(found.from(), found.to(), found.stops().stream()
				.map(stop -> new TimelineStop(stop.id(), stop.line(), stop.reason(), stop.period().start(),
						stop.period().end()))
				.toList(), found.limitReached());
	}

	/** Lines that stand still right now, as far as the machines report it. */
	@GetMapping("/api/lines/open-stops")
	List<OpenStop> openStops() {
		return machineStops.open().stream().map(stop -> new OpenStop(stop.line(), stop.startedAt())).toList();
	}
}

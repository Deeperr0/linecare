package com.linecare.stops;

import com.linecare.catalog.Line;
import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Minutes lost per reason over the last 7 days, today included. */
@RestController
class CauseController {

	private static final int DAYS = 7;

	private final CountedStops countedStops;

	CauseController(CountedStops countedStops) {
		this.countedStops = countedStops;
	}

	record Causes(LocalDate from, LocalDate to, List<TopCauses.Cause> causes, boolean limitReached) {
	}

	@GetMapping("/api/causes/top")
	Causes top(@RequestParam(required = false) Line line) {
		var found = countedStops.lastDays(DAYS);
		var counted = found.stops().stream()
				.filter(stop -> line == null || stop.line() == line)
				.map(stop -> new TopCauses.Counted(stop.reason(), stop.period().length()))
				.toList();
		return new Causes(found.from(), found.to(), TopCauses.calculate(counted), found.limitReached());
	}
}

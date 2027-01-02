package com.linecare.stops;

import com.linecare.catalog.Line;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Lets the tablet show that the machine reported a stop. */
@RestController
class CurrentStopController {

	private final MachineStopService machineStops;

	CurrentStopController(MachineStopService machineStops) {
		this.machineStops = machineStops;
	}

	/** Both fields are null while the line runs. */
	record CurrentStop(String machineStopId, Instant startedAt) {
	}

	@GetMapping("/api/lines/{line}/current-stop")
	CurrentStop current(@PathVariable Line line) {
		return machineStops.current(line).map(stop -> new CurrentStop(stop.id(), stop.startedAt()))
				.orElse(new CurrentStop(null, null));
	}
}

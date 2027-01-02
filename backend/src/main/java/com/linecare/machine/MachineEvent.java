package com.linecare.machine;

import com.linecare.catalog.Line;
import com.linecare.web.Ids;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Instant;

/** A signal from the machine. "Stopped" and "running" of one stop carry the same ID. */
public record MachineEvent(@NotNull @Pattern(regexp = Ids.UUID) String machineStopId, @NotNull Line line,
		@NotNull Type type, @NotNull Instant at) {

	public enum Type { STOPPED, RUNNING }
}

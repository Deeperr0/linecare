package com.linecare.stops;

import java.time.Duration;
import java.time.Instant;

/** A start and an end. */
public record Period(Instant start, Instant end) {

	/** True if the two share some time. Touching at one moment does not count. */
	public boolean overlaps(Period other) {
		return start.isBefore(other.end) && other.start.isBefore(end);
	}

	public Duration length() {
		return Duration.between(start, end);
	}
}

package com.linecare.stops;

import com.linecare.catalog.Reason;
import java.time.Duration;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Adds up lost time per reason. No database and no clock, so it is easy to test. */
public final class TopCauses {

	private TopCauses() {
	}

	/** One stop to count. The reason is null if only the machine reported it. */
	public record Counted(Reason reason, Duration length) {
	}

	public record Cause(Reason reason, long minutes, int stops) {
	}

	/** The biggest cause first. Seconds are added up before rounding to minutes. */
	public static List<Cause> calculate(Collection<Counted> stops) {
		Map<Reason, Duration> time = new HashMap<>();
		Map<Reason, Integer> count = new HashMap<>();
		for (Counted stop : stops) {
			time.merge(stop.reason(), stop.length(), Duration::plus);
			count.merge(stop.reason(), 1, Integer::sum);
		}
		return time.entrySet().stream()
				.sorted(Map.Entry.<Reason, Duration>comparingByValue().reversed()
						.thenComparing(Map.Entry::getKey, Comparator.nullsLast(Comparator.naturalOrder())))
				.map(entry -> new Cause(entry.getKey(), minutes(entry.getValue()), count.get(entry.getKey())))
				.toList();
	}

	public static long minutes(Duration time) {
		return Math.round(time.toSeconds() / 60.0);
	}
}

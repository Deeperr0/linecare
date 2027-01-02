package com.linecare.stops;

import com.google.cloud.firestore.Query;
import com.linecare.catalog.Line;
import com.linecare.catalog.Reason;
import com.linecare.store.FactoryDays;
import com.linecare.store.Store;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** Decides which stops count, each exactly once. Every report uses this, so their totals agree. */
@Component
class CountedStops {

	private static final int LIMIT = 1000;

	private final Store store;
	private final FactoryDays days;

	CountedStops(Store store, FactoryDays days) {
		this.store = store;
		this.days = days;
	}

	/** One stop to count. The reason is null if only the machine reported it. */
	record CountedStop(String id, Line line, Reason reason, Period period) {
	}

	record Result(LocalDate from, LocalDate to, List<CountedStop> stops, boolean limitReached) {
	}

	/** The last days, today included. */
	Result lastDays(int number) {
		LocalDate today = days.today();
		LocalDate from = today.minusDays(number - 1L);

		List<Stop> stops = Store.await(since("stops", "countedStart", from).get()).getDocuments().stream()
				.map(Stop::from).toList();
		List<MachineStop> machineStops = Store.await(since("machineStops", "startedAt", from).get()).getDocuments()
				.stream().map(MachineStop::from).toList();

		List<CountedStop> counted = new ArrayList<>();
		for (Stop stop : stops) {
			counted.add(new CountedStop(stop.id(), stop.line(), stop.reason(), stop.counted()));
		}
		for (MachineStop machine : machineStops) {
			// Nobody gave a reason for these. One that overlaps an undecided operator stop is
			// probably the same event, so it is left out instead of being counted twice.
			if (machine.complete() && machine.matchedStopId() == null
					&& stops.stream().noneMatch(stop -> stop.matchStatus() != MatchStatus.MATCHED
							&& machine.canMatch(stop.line(), stop.reported()))) {
				counted.add(new CountedStop(machine.id(), machine.line(), null, machine.period()));
			}
		}
		return new Result(from, today, counted, stops.size() == LIMIT || machineStops.size() == LIMIT);
	}

	private Query since(String collection, String field, LocalDate from) {
		return store.db().collection(collection)
				.whereGreaterThanOrEqualTo(field, Store.toTimestamp(days.startOf(from)))
				.orderBy(field, Query.Direction.DESCENDING)
				.limit(LIMIT);
	}
}

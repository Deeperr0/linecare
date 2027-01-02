package com.linecare.stops;

import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Query;
import com.google.cloud.firestore.Transaction;
import com.linecare.catalog.Line;
import com.linecare.store.Store;
import java.time.Duration;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Finds which machine stop and which operator stop are the same event. Runs when either of
 * the two arrives: first by the machine stop ID, then by line and overlapping time. If more
 * than one fits, nobody guesses and an engineer chooses.
 */
@Component
public class Matching {

	/** No stop may be longer than this, so an overlapping one can't have started earlier. */
	public static final Duration MAX_STOP = Duration.ofHours(12);
	private static final int MAX_CANDIDATES = 50;

	private final Store store;

	Matching(Store store) {
		this.store = store;
	}

	/** An operator's stop arrived. Reads first, as Firestore transactions require, then writes. */
	Stop saveMatched(Transaction tx, Stop stop) {
		MachineStop match = null;
		boolean severalFit = false;
		if (stop.reportedMachineStopId() != null) {
			DocumentSnapshot doc = Store.await(tx.get(machineStops().document(stop.reportedMachineStopId())));
			if (doc.exists() && MachineStop.from(doc).canMatch(stop.line(), stop.reported())) {
				match = MachineStop.from(doc);
			}
		}
		// With a known ID whose end hasn't arrived yet, wait for it instead of guessing by time.
		if (match == null && stop.reportedMachineStopId() == null) {
			List<MachineStop> fitting = machineStopsFor(tx, stop);
			match = fitting.size() == 1 ? fitting.getFirst() : null;
			severalFit = fitting.size() > 1;
		}

		Stop result = match != null ? stop.matchedTo(match)
				: severalFit ? stop.withStatus(MatchStatus.NEEDS_CHOICE) : stop;
		tx.set(stops().document(stop.id()), result.toMap());
		if (match != null) {
			tx.set(machineStops().document(match.id()), match.matchedTo(stop.id()).toMap());
		}
		return result;
	}

	/** A machine stop got its start and its end. */
	void saveMatched(Transaction tx, MachineStop machine) {
		List<Stop> nearby = Store.await(tx.get(around(stops(), machine.line(), machine.period()))).getDocuments()
				.stream().map(Stop::from)
				.filter(stop -> stop.matchStatus() == MatchStatus.UNMATCHED
						|| stop.matchStatus() == MatchStatus.NEEDS_CHOICE)
				.filter(stop -> machine.canMatch(stop.line(), stop.reported()))
				.toList();

		List<Stop> named = nearby.stream().filter(stop -> machine.id().equals(stop.reportedMachineStopId())).toList();
		List<Stop> fitting = !named.isEmpty() ? named
				: nearby.stream().filter(stop -> stop.reportedMachineStopId() == null).toList();

		if (fitting.size() == 1 && fitting.getFirst().matchStatus() == MatchStatus.UNMATCHED) {
			Stop stop = fitting.getFirst();
			tx.set(stops().document(stop.id()), stop.matchedTo(machine).toMap());
			tx.set(machineStops().document(machine.id()), machine.matchedTo(stop.id()).toMap());
			return;
		}
		for (Stop stop : fitting) {
			if (stop.matchStatus() == MatchStatus.UNMATCHED) {
				tx.set(stops().document(stop.id()), stop.withStatus(MatchStatus.NEEDS_CHOICE).toMap());
			}
		}
		tx.set(machineStops().document(machine.id()), machine.toMap());
	}

	List<MachineStop> machineStopsFor(Transaction tx, Stop stop) {
		return Store.await(tx.get(around(machineStops(), stop.line(), stop.reported()))).getDocuments().stream()
				.map(MachineStop::from)
				.filter(machine -> machine.canMatch(stop.line(), stop.reported()))
				.toList();
	}

	private static Query around(CollectionReference collection, Line line, Period period) {
		return collection.whereEqualTo("lineId", line.name())
				.whereGreaterThan("startedAt", Store.toTimestamp(period.start().minus(MAX_STOP)))
				.whereLessThan("startedAt", Store.toTimestamp(period.end()))
				.orderBy("startedAt", Query.Direction.DESCENDING)
				.limit(MAX_CANDIDATES);
	}

	CollectionReference stops() {
		return store.db().collection("stops");
	}

	CollectionReference machineStops() {
		return store.db().collection("machineStops");
	}

	DocumentReference stop(String id) {
		return stops().document(id);
	}
}

package com.linecare.stops;

import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.linecare.catalog.Line;
import com.linecare.export.StopExport;
import com.linecare.machine.MachineEvent;
import com.linecare.store.FactoryDays;
import com.linecare.store.Store;
import com.linecare.web.ApiException;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.BinaryOperator;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Keeps the machine's own record of stops. Repeated or swapped messages change nothing. */
@Service
public class MachineStopService {

	private static final Logger log = LoggerFactory.getLogger(MachineStopService.class);

	private final Store store;
	private final Matching matching;
	private final FactoryDays days;
	private final StopExport export;

	MachineStopService(Store store, Matching matching, FactoryDays days, StopExport export) {
		this.store = store;
		this.matching = matching;
		this.days = days;
		this.export = export;
	}

	public void record(MachineEvent event) {
		if (event.at().isAfter(days.now().plus(Duration.ofMinutes(2)))) {
			throw ApiException.invalid("in_the_future", "The signal is from the future.");
		}
		DocumentReference ref = matching.machineStops().document(event.machineStopId());
		store.inTransaction(tx -> {
			DocumentSnapshot doc = Store.await(tx.get(ref));
			MachineStop before = doc.exists() ? MachineStop.from(doc)
					: new MachineStop(event.machineStopId(), event.line(), null, null, null);
			if (before.line() != event.line()) {
				throw ApiException.invalid("wrong_line", "This machine stop belongs to another line.");
			}

			// The first message of each kind counts. A repeat finds the field already filled.
			MachineStop after = switch (event.type()) {
				case STOPPED -> before.startedAt() != null ? before
						: new MachineStop(before.id(), before.line(), event.at(), before.endedAt(), null);
				case RUNNING -> before.endedAt() != null ? before
						: new MachineStop(before.id(), before.line(), before.startedAt(), event.at(), null);
			};
			if (after.equals(before)) {
				return null;
			}
			if (after.complete()) {
				if (!after.endedAt().isAfter(after.startedAt())
						|| after.period().length().compareTo(Matching.MAX_STOP) > 0) {
					throw ApiException.invalid("bad_times", "The machine's start and end don't fit together.");
				}
				matching.saveMatched(tx, after);
			}
			else {
				tx.set(ref, after.toMap());
			}
			return null;
		});
		log.info("machine.{} id={}", event.type(), event.machineStopId());
		export.sendPending();
	}

	/** The stop that is going on right now, as far as the machine knows. */
	public Optional<MachineStop> current(Line line) {
		Instant oldest = days.now().minus(Matching.MAX_STOP);
		return Store.await(matching.machineStops().whereEqualTo("lineId", line.name()).whereEqualTo("open", true)
				.limit(20).get()).getDocuments().stream()
				.map(MachineStop::from)
				.filter(stop -> stop.startedAt().isAfter(oldest))
				.max(Comparator.comparing(MachineStop::startedAt));
	}

	/** At most one stop per line. */
	public List<MachineStop> open() {
		Instant oldest = days.now().minus(Matching.MAX_STOP);
		return Store.await(matching.machineStops().whereEqualTo("open", true).limit(50).get()).getDocuments().stream()
				.map(MachineStop::from)
				.filter(stop -> stop.startedAt().isAfter(oldest))
				.collect(Collectors.toMap(MachineStop::line, stop -> stop,
						BinaryOperator.maxBy(Comparator.comparing(MachineStop::startedAt))))
				.values().stream().sorted(Comparator.comparing(MachineStop::line)).toList();
	}
}

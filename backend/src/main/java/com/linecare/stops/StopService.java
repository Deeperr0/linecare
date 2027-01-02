package com.linecare.stops;

import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Query;
import com.google.cloud.firestore.Transaction;
import com.linecare.catalog.Line;
import com.linecare.catalog.Reason;
import com.linecare.export.StopExport;
import com.linecare.store.FactoryDays;
import com.linecare.store.Store;
import com.linecare.web.Actor;
import com.linecare.web.ApiException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class StopService {

	private static final Logger log = LoggerFactory.getLogger(StopService.class);

	/** Tablet clocks are never exactly right. */
	private static final Duration CLOCK_TOLERANCE = Duration.ofMinutes(2);
	private static final Duration MAX_AGE = Duration.ofDays(30);
	private static final int LIST_LIMIT = 200;

	private final Store store;
	private final Matching matching;
	private final FactoryDays days;
	private final StopExport export;

	StopService(Store store, Matching matching, FactoryDays days, StopExport export) {
		this.store = store;
		this.matching = matching;
		this.days = days;
		this.export = export;
	}

	public record Saved(Stop stop, boolean created) {
	}

	public record Page(List<Stop> stops, boolean limitReached) {
	}

	/**
	 * Saves a stop under the ID that the tablet made. Sending it twice is harmless: the check
	 * and the save are one transaction, so two requests at once can't both create it.
	 */
	public Saved save(String id, Line line, Period period, Reason reason, String machineStopId, Actor operator) {
		Instant now = days.now();
		checkTimes(period, now);
		Stop sent = new Stop(id, line, period, period, reason, reason, operator.uid(), operator.name(), now,
				machineStopId, MatchStatus.UNMATCHED, null, 1, true);

		Saved saved = store.inTransaction(tx -> {
			DocumentSnapshot existing = Store.await(tx.get(matching.stop(id)));
			if (existing.exists()) {
				Stop earlier = Stop.from(existing);
				if (!sent.isRepeatOf(earlier)) {
					throw ApiException.conflict("different_stop", "This ID was already used for a different stop.");
				}
				return new Saved(earlier, false);
			}
			return new Saved(matching.saveMatched(tx, sent), true);
		});
		log.info("stop.{} id={} by={}", saved.created() ? "saved" : "repeated", id, operator.uid());
		export.sendPending();
		return saved;
	}

	private static void checkTimes(Period period, Instant now) {
		if (!period.end().isAfter(period.start())) {
			throw ApiException.invalid("end_before_start", "The end must be after the start.");
		}
		if (period.end().isAfter(now.plus(CLOCK_TOLERANCE))) {
			throw ApiException.invalid("in_the_future", "The stop ends in the future. Check the tablet's clock.");
		}
		if (period.length().compareTo(Matching.MAX_STOP) > 0) {
			throw ApiException.invalid("too_long", "A stop can't be longer than 12 hours.");
		}
		if (period.start().isBefore(now.minus(MAX_AGE))) {
			throw ApiException.invalid("too_old", "The stop is more than 30 days old.");
		}
	}

	/** Stops of the last days, newest first. */
	public Page list(int lastDays, Line line) {
		Instant from = days.startOf(days.today().minusDays(lastDays - 1L));
		Query query = store.db().collection("stops").whereGreaterThanOrEqualTo("countedStart", Store.toTimestamp(from))
				.orderBy("countedStart", Query.Direction.DESCENDING)
				.limit(LIST_LIMIT + 1);
		List<Stop> found = Store.await(query.get()).getDocuments().stream().map(Stop::from).toList();
		boolean limitReached = found.size() > LIST_LIMIT;
		return new Page(found.stream().limit(LIST_LIMIT).filter(stop -> line == null || stop.line() == line).toList(),
				limitReached);
	}

	/**
	 * Changes the reason and keeps the old one, in one transaction. The engineer also sends the
	 * reason they saw. If a colleague changed it meanwhile, nothing is overwritten.
	 */
	public Stop correct(String id, Reason seen, Reason corrected, Actor engineer) {
		Stop result = store.inTransaction(tx -> {
			Stop stop = load(tx, id);
			if (stop.reason() != seen) {
				throw ApiException.conflict("reason_changed", "Someone else changed the reason in the meantime.");
			}
			if (stop.reason() == corrected) {
				throw ApiException.invalid("same_reason", "The stop already has this reason.");
			}
			Stop changed = stop.withReason(corrected);
			tx.create(matching.stop(id).collection("corrections").document(), Map.of(
					"oldReason", seen.name(),
					"newReason", corrected.name(),
					"byUid", engineer.uid(),
					"byName", engineer.name(),
					"at", Store.toTimestamp(days.now())));
			tx.set(matching.stop(id), changed.toMap());
			return changed;
		});
		log.info("stop.corrected id={} from={} to={} by={}", id, seen, corrected, engineer.uid());
		export.sendPending();
		return result;
	}

	public List<MachineStop> candidates(String id) {
		return store.inTransaction(tx -> matching.machineStopsFor(tx, load(tx, id)));
	}

	/** The engineer's answer when several machine stops fit. Null means that none of them does. */
	public Stop choose(String id, String machineStopId, Actor engineer) {
		Stop result = store.inTransaction(tx -> {
			Stop stop = load(tx, id);
			if (machineStopId != null && machineStopId.equals(stop.machineStopId())) {
				return stop;
			}
			if (stop.matchStatus() != MatchStatus.NEEDS_CHOICE) {
				throw ApiException.conflict("already_decided", "This stop no longer needs a choice.");
			}
			if (machineStopId == null) {
				Stop none = stop.withStatus(MatchStatus.NO_MATCH);
				tx.set(matching.stop(id), none.toMap());
				return none;
			}
			DocumentSnapshot doc = Store.await(tx.get(matching.machineStops().document(machineStopId)));
			if (!doc.exists() || !MachineStop.from(doc).canMatch(stop.line(), stop.reported())) {
				throw ApiException.conflict("does_not_fit", "That machine stop doesn't fit or is already taken.");
			}
			MachineStop machine = MachineStop.from(doc);
			Stop matched = stop.matchedTo(machine);
			tx.set(matching.stop(id), matched.toMap());
			tx.set(matching.machineStops().document(machineStopId), machine.matchedTo(id).toMap());
			return matched;
		});
		log.info("stop.match_chosen id={} machineStop={} by={}", id, machineStopId, engineer.uid());
		export.sendPending();
		return result;
	}

	private Stop load(Transaction tx, String id) {
		DocumentSnapshot doc = Store.await(tx.get(matching.stop(id)));
		if (!doc.exists()) {
			throw ApiException.notFound("This stop doesn't exist.");
		}
		return Stop.from(doc);
	}
}

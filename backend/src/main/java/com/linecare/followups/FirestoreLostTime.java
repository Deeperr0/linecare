package com.linecare.followups;

import com.google.cloud.firestore.Query;
import com.linecare.catalog.Line;
import com.linecare.catalog.Reason;
import com.linecare.stops.Stop;
import com.linecare.store.FactoryDays;
import com.linecare.store.Store;
import com.linecare.web.ApiException;
import java.time.Duration;
import java.time.LocalDate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Reads the stops and adds them up here. Fine for one small factory. */
@Component
@ConditionalOnProperty(name = "linecare.impact.source", havingValue = "firestore")
class FirestoreLostTime implements LostTime {

	private static final int LIMIT = 2000;

	private final Store store;
	private final FactoryDays days;

	FirestoreLostTime(Store store, FactoryDays days) {
		this.store = store;
		this.days = days;
	}

	@Override
	public Duration between(Line line, Reason reason, LocalDate first, LocalDate last) {
		Query query = store.db().collection("stops")
				.whereGreaterThanOrEqualTo("countedStart", Store.toTimestamp(days.startOf(first)))
				.whereLessThan("countedStart", Store.toTimestamp(days.startOf(last.plusDays(1))))
				.limit(LIMIT);
		var docs = Store.await(query.get()).getDocuments();
		if (docs.size() == LIMIT) {
			// A total that misses stops would be a wrong answer that looks right.
			throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "too_many_stops",
					"There are too many stops to compare these days.");
		}
		return docs.stream().map(Stop::from)
				.filter(stop -> stop.line() == line && stop.reason() == reason)
				.map(stop -> stop.counted().length())
				.reduce(Duration.ZERO, Duration::plus);
	}
}

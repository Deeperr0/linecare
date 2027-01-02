package com.linecare.stops;

import com.google.cloud.firestore.DocumentSnapshot;
import com.linecare.catalog.Line;
import com.linecare.store.Store;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** A stop reported by the machine. Start or end is missing until that message arrives. */
public record MachineStop(String id, Line line, Instant startedAt, Instant endedAt, String matchedStopId) {

	public boolean open() {
		return startedAt != null && endedAt == null;
	}

	public boolean complete() {
		return startedAt != null && endedAt != null;
	}

	public Period period() {
		return new Period(startedAt, endedAt);
	}

	public boolean canMatch(Line otherLine, Period other) {
		return complete() && matchedStopId == null && line == otherLine && period().overlaps(other);
	}

	public MachineStop matchedTo(String stopId) {
		return new MachineStop(id, line, startedAt, endedAt, stopId);
	}

	public Map<String, Object> toMap() {
		Map<String, Object> map = new HashMap<>();
		map.put("lineId", line.name());
		map.put("startedAt", Store.toTimestamp(startedAt));
		map.put("endedAt", Store.toTimestamp(endedAt));
		map.put("open", open());
		map.put("matchedStopId", matchedStopId);
		return map;
	}

	public static MachineStop from(DocumentSnapshot doc) {
		return new MachineStop(doc.getId(), Line.valueOf(doc.getString("lineId")), Store.toInstant(doc, "startedAt"),
				Store.toInstant(doc, "endedAt"), doc.getString("matchedStopId"));
	}
}

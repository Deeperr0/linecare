package com.linecare.stops;

import com.google.cloud.firestore.DocumentSnapshot;
import com.linecare.catalog.Line;
import com.linecare.catalog.Reason;
import com.linecare.store.Store;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * A stop recorded by an operator.
 *
 * @param reported what the operator's tablet said
 * @param counted what reports use: the machine's times once matched, otherwise the same as reported
 * @param reportedMachineStopId the machine stop the tablet knew about, if any
 * @param version goes up with every change, so an export can tell old from new
 */
public record Stop(String id, Line line, Period reported, Period counted, Reason originalReason, Reason reason,
		String operatorUid, String operatorName, Instant receivedAt, String reportedMachineStopId,
		MatchStatus matchStatus, String machineStopId, long version, boolean exportPending) {

	public Stop withReason(Reason newReason) {
		return new Stop(id, line, reported, counted, originalReason, newReason, operatorUid, operatorName, receivedAt,
				reportedMachineStopId, matchStatus, machineStopId, version + 1, true);
	}

	public Stop matchedTo(MachineStop machine) {
		return new Stop(id, line, reported, machine.period(), originalReason, reason, operatorUid, operatorName,
				receivedAt, reportedMachineStopId, MatchStatus.MATCHED, machine.id(), version + 1, true);
	}

	public Stop withStatus(MatchStatus status) {
		return new Stop(id, line, reported, counted, originalReason, reason, operatorUid, operatorName, receivedAt,
				reportedMachineStopId, status, machineStopId, version, exportPending);
	}

	/** True if the tablet sent the same thing again, for example because our answer got lost. */
	boolean isRepeatOf(Stop other) {
		return line == other.line && reported.equals(other.reported) && originalReason == other.originalReason
				&& operatorUid.equals(other.operatorUid)
				&& java.util.Objects.equals(reportedMachineStopId, other.reportedMachineStopId);
	}

	Map<String, Object> toMap() {
		Map<String, Object> map = new HashMap<>();
		map.put("lineId", line.name());
		map.put("startedAt", Store.toTimestamp(reported.start()));
		map.put("endedAt", Store.toTimestamp(reported.end()));
		map.put("countedStart", Store.toTimestamp(counted.start()));
		map.put("countedEnd", Store.toTimestamp(counted.end()));
		map.put("originalReason", originalReason.name());
		map.put("reason", reason.name());
		map.put("operatorUid", operatorUid);
		map.put("operatorName", operatorName);
		map.put("receivedAt", Store.toTimestamp(receivedAt));
		map.put("reportedMachineStopId", reportedMachineStopId);
		map.put("matchStatus", matchStatus.name());
		map.put("machineStopId", machineStopId);
		map.put("version", version);
		map.put("exportPending", exportPending);
		return map;
	}

	public static Stop from(DocumentSnapshot doc) {
		return new Stop(doc.getId(), Line.valueOf(doc.getString("lineId")),
				new Period(Store.toInstant(doc, "startedAt"), Store.toInstant(doc, "endedAt")),
				new Period(Store.toInstant(doc, "countedStart"), Store.toInstant(doc, "countedEnd")),
				Reason.valueOf(doc.getString("originalReason")), Reason.valueOf(doc.getString("reason")),
				doc.getString("operatorUid"), doc.getString("operatorName"), Store.toInstant(doc, "receivedAt"),
				doc.getString("reportedMachineStopId"), MatchStatus.valueOf(doc.getString("matchStatus")),
				doc.getString("machineStopId"), doc.getLong("version"), doc.getBoolean("exportPending"));
	}
}

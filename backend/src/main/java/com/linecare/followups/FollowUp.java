package com.linecare.followups;

import com.google.cloud.firestore.DocumentSnapshot;
import com.linecare.catalog.Line;
import com.linecare.catalog.Reason;
import com.linecare.store.Store;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/** Something to fix, so that a reason costs fewer minutes on a line. */
record FollowUp(String id, Line line, Reason reason, String assignee, LocalDate dueDate, String createdBy,
		Instant createdAt, String closedBy, Instant closedAt) {

	boolean closed() {
		return closedAt != null;
	}

	FollowUp close(String by, Instant at) {
		return new FollowUp(id, line, reason, assignee, dueDate, createdBy, createdAt, by, at);
	}

	Map<String, Object> toMap() {
		Map<String, Object> map = new HashMap<>();
		map.put("lineId", line.name());
		map.put("reason", reason.name());
		map.put("assignee", assignee);
		map.put("dueDate", dueDate.toString());
		map.put("status", closed() ? "CLOSED" : "OPEN");
		map.put("createdBy", createdBy);
		map.put("createdAt", Store.toTimestamp(createdAt));
		map.put("closedBy", closedBy);
		map.put("closedAt", Store.toTimestamp(closedAt));
		return map;
	}

	static FollowUp from(DocumentSnapshot doc) {
		return new FollowUp(doc.getId(), Line.valueOf(doc.getString("lineId")), Reason.valueOf(doc.getString("reason")),
				doc.getString("assignee"), LocalDate.parse(doc.getString("dueDate")), doc.getString("createdBy"),
				Store.toInstant(doc, "createdAt"), doc.getString("closedBy"), Store.toInstant(doc, "closedAt"));
	}
}

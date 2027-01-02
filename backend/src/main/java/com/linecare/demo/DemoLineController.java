package com.linecare.demo;

import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.FieldValue;
import com.linecare.catalog.Line;
import com.linecare.machine.MachineEvent;
import com.linecare.machine.MachineEventPublisher;
import com.linecare.store.FactoryDays;
import com.linecare.store.Store;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

/** Moves the demo line on. The engineer's page calls this every few seconds while it is open. */
@RestController
class DemoLineController {

	private final Store store;
	private final FactoryDays days;
	private final MachineEventPublisher publisher;
	private final JsonMapper json;
	private final SecureRandom random = new SecureRandom();

	DemoLineController(Store store, FactoryDays days, MachineEventPublisher publisher, JsonMapper json) {
		this.store = store;
		this.days = days;
		this.publisher = publisher;
		this.json = json;
	}

	record DemoState(Line line, boolean stopped, Instant since) {
	}

	/**
	 * New signals are first saved with the line's state and removed only after they were sent.
	 * If sending fails, the next tick sends them again. A double signal is harmless.
	 */
	@PostMapping("/api/demo-line/ticks")
	DemoState tick() {
		DocumentReference ref = store.db().collection("demoLines").document(Line.DEMO.name());
		Instant now = days.now();
		List<String> unsent = new ArrayList<>();

		DemoLine line = store.inTransaction(tx -> {
			unsent.clear();
			DocumentSnapshot doc = Store.await(tx.get(ref));
			DemoLine before = doc.exists() ? read(doc) : DemoLine.start(now);
			DemoLine.Step step = before.tick(now, random);
			if (doc.get("unsent") instanceof List<?> waiting) {
				waiting.forEach(item -> unsent.add((String) item));
			}
			step.events().forEach(event -> unsent.add(json.writeValueAsString(event)));
			tx.set(ref, write(step.next(), List.copyOf(unsent)));
			return step.next();
		});

		for (String event : unsent) {
			publisher.publish(json.readValue(event, MachineEvent.class));
			Store.await(ref.update("unsent", FieldValue.arrayRemove(event)));
		}
		return new DemoState(Line.DEMO, line.stopId() != null, line.since());
	}

	private static DemoLine read(DocumentSnapshot doc) {
		return new DemoLine(doc.getString("stopId"), Store.toInstant(doc, "since"), Store.toInstant(doc, "changesAt"),
				Store.toInstant(doc, "lastTick"));
	}

	private static Map<String, Object> write(DemoLine line, List<String> unsent) {
		Map<String, Object> map = new HashMap<>();
		map.put("stopId", line.stopId());
		map.put("since", Store.toTimestamp(line.since()));
		map.put("changesAt", Store.toTimestamp(line.changesAt()));
		map.put("lastTick", Store.toTimestamp(line.lastTick()));
		map.put("unsent", unsent);
		return map;
	}
}

package com.linecare.export;

import static org.assertj.core.api.Assertions.assertThat;

import com.linecare.ApiTest;
import com.linecare.store.FactoryDays;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class PendingStopExportTest extends ApiTest {

	@Autowired
	private FactoryDays days;

	@Test
	void aFailedSendIsRepeatedAndASuccessfulOneIsNot() {
		saveStop();
		new PendingStopExport(store, days, row -> {
			throw new IllegalStateException("Pub/Sub is down");
		}).sendPending();

		List<StopRow> sent = new ArrayList<>();
		var working = new PendingStopExport(store, days, sent::add);
		working.sendPending();
		working.sendPending();

		assertThat(sent).hasSize(1);
	}

	@Test
	void aCorrectionIsSentAsANewVersion() {
		String id = saveStop();
		List<StopRow> sent = new ArrayList<>();
		var export = new PendingStopExport(store, days, sent::add);
		export.sendPending();
		correct(id);
		export.sendPending();

		assertThat(sent).extracting(StopRow::version).containsExactly(1L, 2L);
		assertThat(sent).extracting(StopRow::reason).containsExactly("OTHER", "CLEANING");
	}

	@Test
	void aChangeDuringSendingIsNotLost() {
		String id = saveStop();
		List<StopRow> sent = new ArrayList<>();
		new PendingStopExport(store, days, row -> {
			sent.add(row);
			correct(id);
		}).sendPending();

		new PendingStopExport(store, days, sent::add).sendPending();

		assertThat(sent).extracting(StopRow::version).containsExactly(1L, 2L);
	}

	private String saveStop() {
		String id = newId();
		put("/api/stops/" + id, OPERATOR, stopJson(minutesAgo(20), minutesAgo(10), "OTHER"));
		return id;
	}

	private void correct(String id) {
		assertThat(post("/api/stops/" + id + "/reason-corrections", ENGINEER,
				"{\"oldReason\":\"OTHER\",\"newReason\":\"CLEANING\"}").status()).isEqualTo(200);
	}
}

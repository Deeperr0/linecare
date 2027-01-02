package com.linecare.export;

import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.linecare.stops.Stop;
import com.linecare.store.FactoryDays;
import com.linecare.store.Store;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The mark "not exported yet" is saved together with the stop itself, so a crash between saving
 * and publishing can't lose it. A stop may be sent twice; the query keeps one row per version.
 */
class PendingStopExport implements StopExport {

	private static final Logger log = LoggerFactory.getLogger(PendingStopExport.class);
	private static final int BATCH = 20;

	private final Store store;
	private final FactoryDays days;
	private final Consumer<StopRow> publisher;

	PendingStopExport(Store store, FactoryDays days, Consumer<StopRow> publisher) {
		this.store = store;
		this.days = days;
		this.publisher = publisher;
	}

	@Override
	public void sendPending() {
		try {
			var pending = Store.await(store.db().collection("stops").whereEqualTo("exportPending", true).limit(BATCH)
					.get()).getDocuments();
			for (DocumentSnapshot doc : pending) {
				Stop stop = Stop.from(doc);
				publisher.accept(StopRow.of(stop, days));
				markExported(doc.getReference(), stop.version());
			}
		}
		catch (RuntimeException e) {
			log.error("export.failed, will be tried again", e);
		}
	}

	/** Only if the stop wasn't changed while we were sending the older version. */
	private void markExported(DocumentReference ref, long sentVersion) {
		store.inTransaction(tx -> {
			DocumentSnapshot doc = Store.await(tx.get(ref));
			if (doc.exists() && doc.getLong("version") == sentVersion) {
				tx.update(ref, "exportPending", false);
			}
			return null;
		});
	}
}

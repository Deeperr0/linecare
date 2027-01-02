package com.linecare.store;

import com.google.api.core.ApiFuture;
import com.google.cloud.Timestamp;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.Transaction;
import com.linecare.web.ApiException;
import java.time.Instant;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Small helpers around the Firestore client: waiting, errors and times. */
@Component
public class Store {

	private static final int TIMEOUT_SECONDS = 15;

	private final Firestore firestore;

	Store(Firestore firestore) {
		this.firestore = firestore;
	}

	public Firestore db() {
		return firestore;
	}

	/** Runs all reads and writes as one unit: either everything is saved or nothing is. */
	public <T> T inTransaction(Transaction.Function<T> work) {
		return await(firestore.runTransaction(work));
	}

	/** Waits for Firestore. If it can't answer, the caller gets 503 and may try again. */
	public static <T> T await(ApiFuture<T> future) {
		try {
			return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw unavailable(e);
		}
		catch (TimeoutException e) {
			throw unavailable(e);
		}
		catch (ExecutionException e) {
			// A refusal thrown inside a transaction arrives wrapped. Hand on the original.
			for (Throwable cause = e; cause != null; cause = cause.getCause()) {
				if (cause instanceof ApiException refusal) {
					throw refusal;
				}
			}
			throw unavailable(e);
		}
	}

	public static Timestamp toTimestamp(Instant time) {
		return time == null ? null : Timestamp.ofTimeSecondsAndNanos(time.getEpochSecond(), time.getNano());
	}

	public static Instant toInstant(DocumentSnapshot doc, String field) {
		Timestamp value = doc.getTimestamp(field);
		return value == null ? null : Instant.ofEpochSecond(value.getSeconds(), value.getNanos());
	}

	private static ApiException unavailable(Exception cause) {
		ApiException e = new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "storage_unavailable",
				"The data can't be reached right now. Try again in a moment.");
		e.initCause(cause);
		return e;
	}
}

package com.linecare.export;

/** Sends saved and changed stops to BigQuery. */
public interface StopExport {

	/**
	 * Sends every stop that is still marked as not exported, up to a limit. Never throws: a stop
	 * that can't be sent stays marked, and the next save or tick tries again.
	 */
	void sendPending();
}

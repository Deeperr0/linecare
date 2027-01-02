package com.linecare.stops;

/** How an operator's stop relates to what the machine reported. */
public enum MatchStatus {
	/** No machine stop found yet. One may still arrive. */
	UNMATCHED,
	/** Belongs to one machine stop. The machine's times count. */
	MATCHED,
	/** Several are possible, so an engineer has to choose. */
	NEEDS_CHOICE,
	/** An engineer said that none of them fits. */
	NO_MATCH
}

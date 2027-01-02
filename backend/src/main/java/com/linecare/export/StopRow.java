package com.linecare.export;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.linecare.stops.Stop;
import com.linecare.store.FactoryDays;
import java.time.Instant;
import java.time.LocalDate;

/** One line in the BigQuery table. The names are the column names, see infra/stop-versions.json. */
public record StopRow(
		@JsonProperty("stop_id") String stopId,
		@JsonProperty("version") long version,
		@JsonProperty("line") String line,
		@JsonProperty("reason") String reason,
		@JsonProperty("started_at") Instant startedAt,
		@JsonProperty("ended_at") Instant endedAt,
		@JsonProperty("day") LocalDate day,
		@JsonProperty("seconds") long seconds) {

	static StopRow of(Stop stop, FactoryDays days) {
		return new StopRow(stop.id(), stop.version(), stop.line().name(), stop.reason().name(),
				stop.counted().start(), stop.counted().end(), days.dayOf(stop.counted().start()),
				stop.counted().length().toSeconds());
	}
}

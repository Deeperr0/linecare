package com.linecare.store;

import com.linecare.config.LineCareProperties;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.stereotype.Component;

/** Days as the factory sees them, including summer time. */
@Component
public class FactoryDays {

	private final Clock clock;
	private final ZoneId zone;

	FactoryDays(Clock clock, LineCareProperties properties) {
		this.clock = clock;
		this.zone = properties.timeZone();
	}

	/** Cut to milliseconds, like every time we store. */
	public Instant now() {
		return Instant.ofEpochMilli(clock.millis());
	}

	public LocalDate today() {
		return dayOf(now());
	}

	public LocalDate dayOf(Instant time) {
		return LocalDate.ofInstant(time, zone);
	}

	public Instant startOf(LocalDate day) {
		return day.atStartOfDay(zone).toInstant();
	}

	public ZoneId zone() {
		return zone;
	}
}

package com.linecare.followups;

import com.linecare.catalog.Line;
import com.linecare.catalog.Reason;
import java.time.Duration;
import java.time.LocalDate;

/** How long a line stood still for one reason. Both days are included. */
interface LostTime {

	Duration between(Line line, Reason reason, LocalDate first, LocalDate last);
}

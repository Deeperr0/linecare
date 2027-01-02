package com.linecare.stops;

import static com.linecare.catalog.Reason.CLEANING;
import static com.linecare.catalog.Reason.MATERIAL_JAM;
import static org.assertj.core.api.Assertions.assertThat;

import com.linecare.stops.TopCauses.Cause;
import com.linecare.stops.TopCauses.Counted;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class TopCausesTest {

	@Test
	void addsUpMinutesPerReasonWithTheBiggestFirst() {
		var causes = TopCauses.calculate(List.of(
				new Counted(CLEANING, Duration.ofMinutes(10)),
				new Counted(MATERIAL_JAM, Duration.ofMinutes(25)),
				new Counted(CLEANING, Duration.ofMinutes(5)),
				new Counted(null, Duration.ofMinutes(20))));

		assertThat(causes).containsExactly(
				new Cause(MATERIAL_JAM, 25, 1), new Cause(null, 20, 1), new Cause(CLEANING, 15, 2));
	}

	@Test
	void roundsOnlyTheTotal() {
		// Each is 20 seconds. Rounded one by one they would be 0 minutes.
		var short20 = new Counted(CLEANING, Duration.ofSeconds(20));

		assertThat(TopCauses.calculate(List.of(short20, short20, short20))).containsExactly(new Cause(CLEANING, 1, 3));
	}

	@Test
	void noStopsGiveNoCauses() {
		assertThat(TopCauses.calculate(List.of())).isEmpty();
	}
}

package com.linecare.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.ZoneId;
import java.util.regex.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** All LineCare settings. A missing or inconsistent value stops the app at startup. */
@Validated
@ConfigurationProperties("linecare")
public record LineCareProperties(
		@NotBlank String projectId,
		@NotNull ZoneId timeZone,
		@Min(1) int requestsPerMinute,
		@NotNull @Valid MachineEvents machineEvents,
		@NotNull @Valid Export export,
		@NotNull @Valid Impact impact) {

	public enum Delivery { DIRECT, PUBSUB }

	public enum ImpactSource { FIRESTORE, BIGQUERY }

	public record MachineEvents(@NotNull Delivery delivery, String topic, String pushAudience,
			String pushServiceAccount) {

		public MachineEvents {
			if (delivery == Delivery.PUBSUB
					&& (isBlank(topic) || isBlank(pushAudience) || isBlank(pushServiceAccount))) {
				throw new IllegalArgumentException("Delivery through Pub/Sub needs MACHINE_EVENTS_TOPIC, "
						+ "MACHINE_EVENTS_PUSH_AUDIENCE and MACHINE_EVENTS_PUSH_SERVICE_ACCOUNT");
			}
		}
	}

	public record Export(String topic) {

		public boolean enabled() {
			return !isBlank(topic);
		}
	}

	public record Impact(@NotNull ImpactSource source, String table) {

		// The table name becomes part of the query text, so its shape is checked.
		private static final Pattern TABLE = Pattern.compile("[a-z][a-z0-9-]{4,28}[a-z0-9]\\.\\w{1,100}\\.\\w{1,100}");

		public Impact {
			if (source == ImpactSource.BIGQUERY && (table == null || !TABLE.matcher(table).matches())) {
				throw new IllegalArgumentException("IMPACT_TABLE must look like project.dataset.table");
			}
		}
	}

	private static boolean isBlank(String value) {
		return value == null || value.isBlank();
	}
}

package com.linecare.followups;

import com.google.cloud.bigquery.BigQuery;
import com.google.cloud.bigquery.BigQueryException;
import com.google.cloud.bigquery.BigQueryOptions;
import com.google.cloud.bigquery.QueryJobConfiguration;
import com.google.cloud.bigquery.QueryParameterValue;
import com.linecare.catalog.Line;
import com.linecare.catalog.Reason;
import com.linecare.config.LineCareProperties;
import com.linecare.web.ApiException;
import java.time.Duration;
import java.time.LocalDate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Asks BigQuery. The table has one row per version of a stop, and only the newest counts. */
@Component
@ConditionalOnProperty(name = "linecare.impact.source", havingValue = "bigquery")
class BigQueryLostTime implements LostTime {

	/** BigQuery refuses the query, free of charge, if it would read more than this. */
	static final long MAX_BYTES = 100L * 1024 * 1024;

	private final BigQuery bigQuery;
	private final String table;

	BigQueryLostTime(LineCareProperties properties) {
		this.bigQuery = BigQueryOptions.newBuilder().setProjectId(properties.projectId()).build().getService();
		this.table = properties.impact().table();
	}

	@Override
	public Duration between(Line line, Reason reason, LocalDate first, LocalDate last) {
		try {
			var rows = bigQuery.query(query(table, line, reason, first, last)).iterateAll().iterator();
			return Duration.ofSeconds(rows.next().get("seconds").getLongValue());
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw unavailable(e);
		}
		catch (BigQueryException e) {
			throw unavailable(e);
		}
	}

	static QueryJobConfiguration query(String table, Line line, Reason reason, LocalDate first, LocalDate last) {
		// The newest version is picked before filtering. Otherwise a corrected stop would
		// still be found under its old reason. The table name was checked at startup.
		String sql = """
				SELECT COALESCE(SUM(seconds), 0) AS seconds
				FROM (
				  SELECT * FROM `%s`
				  WHERE TRUE
				  QUALIFY ROW_NUMBER() OVER (PARTITION BY stop_id ORDER BY version DESC) = 1
				)
				WHERE line = @line AND reason = @reason AND day BETWEEN @first AND @last
				""".formatted(table);
		return QueryJobConfiguration.newBuilder(sql)
				.addNamedParameter("line", QueryParameterValue.string(line.name()))
				.addNamedParameter("reason", QueryParameterValue.string(reason.name()))
				.addNamedParameter("first", QueryParameterValue.date(first.toString()))
				.addNamedParameter("last", QueryParameterValue.date(last.toString()))
				.setMaximumBytesBilled(MAX_BYTES)
				.setUseLegacySql(false)
				.setJobTimeoutMs(10_000L)
				.build();
	}

	private static ApiException unavailable(Exception cause) {
		ApiException e = new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "reports_unavailable",
				"The comparison can't be calculated right now.");
		e.initCause(cause);
		return e;
	}
}

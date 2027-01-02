package com.linecare.web;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.boot.jackson.JacksonComponent;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

/** Reads times like 2027-01-04T09:30:00.000Z and nothing else, for example no numbers. */
@JacksonComponent
class StrictTimes extends ValueDeserializer<Instant> {

	@Override
	public Instant deserialize(JsonParser parser, DeserializationContext context) {
		if (parser.currentToken() != JsonToken.VALUE_STRING) {
			return (Instant) context.handleUnexpectedToken(Instant.class, parser);
		}
		String text = parser.getString();
		try {
			// Firestore keeps less detail than Java. Cutting here keeps repeats equal.
			return Instant.parse(text).truncatedTo(ChronoUnit.MILLIS);
		}
		catch (DateTimeException e) {
			return (Instant) context.handleWeirdStringValue(Instant.class, text, "not a UTC time");
		}
	}
}

package com.linecare.machine;

import com.linecare.stops.MachineStopService;
import com.linecare.web.ApiException;
import jakarta.validation.Validator;
import java.util.Base64;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Pub/Sub calls this with each message. The token was checked before (SecurityConfig), but a
 * genuine sender can still send a broken message, so the content is checked as well.
 */
@RestController
class MachineEventController {

	private final MachineStopService machineStops;
	private final JsonMapper json;
	private final Validator validator;

	MachineEventController(MachineStopService machineStops, JsonMapper json, Validator validator) {
		this.machineStops = machineStops;
		this.json = json;
		this.validator = validator;
	}

	/** Any answer other than 2xx makes Pub/Sub send the message again later. */
	@PostMapping("/internal/machine-events")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void receive(@RequestBody JsonNode envelope) {
		machineStops.record(read(envelope));
	}

	private MachineEvent read(JsonNode envelope) {
		JsonNode data = envelope.path("message").path("data");
		if (!data.isString()) {
			throw ApiException.invalid("bad_message", "The message has no data.");
		}
		MachineEvent event;
		try {
			event = json.readValue(Base64.getDecoder().decode(data.stringValue()), MachineEvent.class);
		}
		catch (IllegalArgumentException | JacksonException e) {
			throw ApiException.invalid("bad_message", "The message data can't be read.");
		}
		if (event == null || !validator.validate(event).isEmpty()) {
			throw ApiException.invalid("bad_message", "The message data is incomplete.");
		}
		return event;
	}
}

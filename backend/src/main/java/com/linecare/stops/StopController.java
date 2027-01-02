package com.linecare.stops;

import com.linecare.catalog.Line;
import com.linecare.catalog.Reason;
import com.linecare.web.Actor;
import com.linecare.web.Ids;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Who may call these is decided in SecurityConfig. */
@RestController
@RequestMapping("/api/stops")
class StopController {

	private final StopService stops;

	StopController(StopService stops) {
		this.stops = stops;
	}

	record StopRequest(@NotNull Line line, @NotNull Instant startedAt, @NotNull Instant endedAt,
			@NotNull Reason reason, @Pattern(regexp = Ids.UUID) String machineStopId) {
	}

	record CorrectionRequest(@NotNull Reason oldReason, @NotNull Reason newReason) {
	}

	/** A machine stop's ID, or "none". */
	record MatchRequest(@NotNull @Pattern(regexp = Ids.UUID + "|none") String machineStopId) {
	}

	record StopView(String id, Line line, Instant startedAt, Instant endedAt, Reason originalReason, Reason reason,
			String operator, MatchStatus match) {

		static StopView of(Stop stop) {
			return new StopView(stop.id(), stop.line(), stop.counted().start(), stop.counted().end(),
					stop.originalReason(), stop.reason(), stop.operatorName(), stop.matchStatus());
		}
	}

	record StopList(List<StopView> stops, boolean limitReached) {
	}

	record Candidate(String id, Instant startedAt, Instant endedAt) {
	}

	@PutMapping("/{id}")
	ResponseEntity<StopView> save(@PathVariable String id, @Valid @RequestBody StopRequest body,
			@AuthenticationPrincipal Jwt user) {
		var saved = stops.save(Ids.require(id), body.line(), new Period(body.startedAt(), body.endedAt()),
				body.reason(), body.machineStopId(), Actor.of(user));
		return ResponseEntity.status(saved.created() ? HttpStatus.CREATED : HttpStatus.OK)
				.body(StopView.of(saved.stop()));
	}

	@GetMapping
	StopList list(@RequestParam(defaultValue = "7") @Min(1) @Max(31) int days,
			@RequestParam(required = false) Line line) {
		var page = stops.list(days, line);
		return new StopList(page.stops().stream().map(StopView::of).toList(), page.limitReached());
	}

	@PostMapping("/{id}/reason-corrections")
	StopView correct(@PathVariable String id, @Valid @RequestBody CorrectionRequest body,
			@AuthenticationPrincipal Jwt user) {
		return StopView.of(stops.correct(Ids.require(id), body.oldReason(), body.newReason(), Actor.of(user)));
	}

	@GetMapping("/{id}/match-candidates")
	List<Candidate> candidates(@PathVariable String id) {
		return stops.candidates(Ids.require(id)).stream()
				.map(machine -> new Candidate(machine.id(), machine.startedAt(), machine.endedAt())).toList();
	}

	@PostMapping("/{id}/match")
	StopView choose(@PathVariable String id, @Valid @RequestBody MatchRequest body,
			@AuthenticationPrincipal Jwt user) {
		String chosen = "none".equals(body.machineStopId()) ? null : body.machineStopId();
		return StopView.of(stops.choose(Ids.require(id), chosen, Actor.of(user)));
	}
}

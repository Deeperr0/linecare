package com.linecare.followups;

import com.linecare.catalog.Line;
import com.linecare.catalog.Reason;
import com.linecare.web.Actor;
import com.linecare.web.Ids;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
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
import org.springframework.web.bind.annotation.RestController;

/** Who may call these is decided in SecurityConfig. */
@RestController
@RequestMapping("/api/follow-ups")
class FollowUpController {

	private final FollowUpService followUps;

	FollowUpController(FollowUpService followUps) {
		this.followUps = followUps;
	}

	/** Who created or closed it is not accepted here. The server takes that from the token. */
	record FollowUpRequest(@NotNull Line line, @NotNull Reason reason,
			@NotBlank @Size(max = 80) @Pattern(regexp = "[^\\p{Cntrl}]*") String assignee,
			@NotNull LocalDate dueDate) {
	}

	record FollowUpView(String id, Line line, Reason reason, String assignee, LocalDate dueDate, String createdBy,
			String closedBy, Instant closedAt) {

		static FollowUpView of(FollowUp it) {
			return new FollowUpView(it.id(), it.line(), it.reason(), it.assignee(), it.dueDate(), it.createdBy(),
					it.closedBy(), it.closedAt());
		}
	}

	@GetMapping
	List<FollowUpView> list() {
		return followUps.list().stream().map(FollowUpView::of).toList();
	}

	@PutMapping("/{id}")
	ResponseEntity<FollowUpView> save(@PathVariable String id, @Valid @RequestBody FollowUpRequest body,
			@AuthenticationPrincipal Jwt user) {
		var saved = followUps.save(Ids.require(id), body.line(), body.reason(), body.assignee().strip(),
				body.dueDate(), Actor.of(user));
		return ResponseEntity.status(saved.created() ? HttpStatus.CREATED : HttpStatus.OK)
				.body(FollowUpView.of(saved.followUp()));
	}

	@PostMapping("/{id}/close")
	FollowUpView close(@PathVariable String id, @AuthenticationPrincipal Jwt user) {
		return FollowUpView.of(followUps.close(Ids.require(id), Actor.of(user)));
	}

	@GetMapping("/{id}/impact")
	FollowUpService.Impact impact(@PathVariable String id) {
		return followUps.impact(Ids.require(id));
	}
}

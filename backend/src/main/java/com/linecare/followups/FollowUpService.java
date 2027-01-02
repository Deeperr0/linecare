package com.linecare.followups;

import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Query;
import com.linecare.catalog.Line;
import com.linecare.catalog.Reason;
import com.linecare.stops.TopCauses;
import com.linecare.store.FactoryDays;
import com.linecare.store.Store;
import com.linecare.web.Actor;
import com.linecare.web.ApiException;
import java.time.LocalDate;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
class FollowUpService {

	private static final Logger log = LoggerFactory.getLogger(FollowUpService.class);
	private static final int LIST_LIMIT = 100;
	static final int COMPARED_DAYS = 7;

	private final Store store;
	private final FactoryDays days;
	private final LostTime lostTime;

	FollowUpService(Store store, FactoryDays days, LostTime lostTime) {
		this.store = store;
		this.days = days;
		this.lostTime = lostTime;
	}

	record Saved(FollowUp followUp, boolean created) {
	}

	/** Minutes after is null until enough days have passed. Ready on is the first day it can be shown. */
	record Impact(long minutesBefore, Long minutesAfter, LocalDate readyOn) {
	}

	List<FollowUp> list() {
		return Store.await(followUps().orderBy("createdAt", Query.Direction.DESCENDING).limit(LIST_LIMIT).get())
				.getDocuments().stream().map(FollowUp::from).toList();
	}

	/** Creates a follow-up, or changes who does it and until when while it is open. */
	Saved save(String id, Line line, Reason reason, String assignee, LocalDate dueDate, Actor engineer) {
		Saved saved = store.inTransaction(tx -> {
			DocumentSnapshot doc = Store.await(tx.get(followUps().document(id)));
			FollowUp before = doc.exists() ? FollowUp.from(doc) : null;
			if (before != null && (before.line() != line || before.reason() != reason)) {
				throw ApiException.conflict("different_follow_up", "This ID belongs to another follow-up.");
			}
			if (before != null && before.assignee().equals(assignee) && before.dueDate().equals(dueDate)) {
				return new Saved(before, false);
			}
			if (before != null && before.closed()) {
				throw ApiException.conflict("already_closed", "This follow-up is closed.");
			}
			if (dueDate.isBefore(days.today()) || dueDate.isAfter(days.today().plusYears(1))) {
				throw ApiException.invalid("bad_due_date", "The due date must be between today and one year from now.");
			}
			FollowUp after = new FollowUp(id, line, reason, assignee, dueDate,
					before == null ? engineer.name() : before.createdBy(),
					before == null ? days.now() : before.createdAt(), null, null);
			tx.set(followUps().document(id), after.toMap());
			return new Saved(after, before == null);
		});
		log.info("follow_up.saved id={} by={}", id, engineer.uid());
		return saved;
	}

	/** Closing twice keeps the first closing date, because the comparison depends on it. */
	FollowUp close(String id, Actor engineer) {
		FollowUp result = store.inTransaction(tx -> {
			FollowUp followUp = load(Store.await(tx.get(followUps().document(id))));
			if (followUp.closed()) {
				return followUp;
			}
			FollowUp closed = followUp.close(engineer.name(), days.now());
			tx.set(followUps().document(id), closed.toMap());
			return closed;
		});
		log.info("follow_up.closed id={} by={}", id, engineer.uid());
		return result;
	}

	/** The 7 full days before the closing day against the 7 full days after it. */
	Impact impact(String id) {
		FollowUp followUp = load(Store.await(followUps().document(id).get()));
		if (!followUp.closed()) {
			throw ApiException.conflict("still_open", "Close the follow-up first.");
		}
		LocalDate closed = days.dayOf(followUp.closedAt());
		LocalDate readyOn = closed.plusDays(COMPARED_DAYS + 1L);
		long before = minutes(followUp, closed.minusDays(COMPARED_DAYS), closed.minusDays(1));
		Long after = days.today().isBefore(readyOn) ? null
				: minutes(followUp, closed.plusDays(1), closed.plusDays(COMPARED_DAYS));
		return new Impact(before, after, readyOn);
	}

	private long minutes(FollowUp followUp, LocalDate first, LocalDate last) {
		return TopCauses.minutes(lostTime.between(followUp.line(), followUp.reason(), first, last));
	}

	private static FollowUp load(DocumentSnapshot doc) {
		if (!doc.exists()) {
			throw ApiException.notFound("This follow-up doesn't exist.");
		}
		return FollowUp.from(doc);
	}

	private CollectionReference followUps() {
		return store.db().collection("followUps");
	}
}

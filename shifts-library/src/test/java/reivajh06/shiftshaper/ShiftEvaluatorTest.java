package reivajh06.shiftshaper;

import org.junit.jupiter.api.Test;
import reivajh06.shiftshaper.architecture.domain.model.schedule.Schedule;
import reivajh06.shiftshaper.architecture.domain.model.schedule.Shift;
import reivajh06.shiftshaper.architecture.domain.model.schedule.TimeSlot;
import reivajh06.shiftshaper.architecture.domain.model.schedule.WorkDay;
import reivajh06.shiftshaper.architecture.domain.services.ShiftEvaluator;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static reivajh06.shiftshaper.architecture.domain.model.ShiftIncident.*;

class ShiftEvaluatorTest {

	private static final ShiftEvaluator EVALUATOR = new ShiftEvaluator(Duration.ofMinutes(10));

	private static final Schedule OFFICE = new Schedule(List.of(new WorkDay(DayOfWeek.MONDAY, List.of(
			Shift.continuous(new TimeSlot(LocalTime.of(9, 0), Duration.ofHours(8)))))));

	private static final Schedule RESTAURANT = new Schedule(List.of(new WorkDay(DayOfWeek.MONDAY, List.of(
			Shift.split(new TimeSlot(LocalTime.of(8, 0), Duration.ofHours(5)), new TimeSlot(LocalTime.of(15, 0), Duration.ofHours(3)))))));

	private static final Schedule HOSPITAL = new Schedule(List.of(new WorkDay(DayOfWeek.MONDAY, List.of(
			Shift.continuous(new TimeSlot(LocalTime.of(22, 0), Duration.ofHours(8)))))));

	@Test
	void on_time_shift_has_no_incidents() {
		assertEquals(List.of(), EVALUATOR.incidentsOf(OFFICE, at("2026-12-14T09:05"), at("2026-12-14T16:55")));
	}

	@Test
	void late_and_early_leave_are_judged_with_the_tolerance() {
		assertEquals(List.of(LATE), EVALUATOR.incidentsOf(OFFICE, at("2026-12-14T09:11"), at("2026-12-14T17:00")));
		assertEquals(List.of(EARLY_LEAVE), EVALUATOR.incidentsOf(OFFICE, at("2026-12-14T09:00"), at("2026-12-14T16:49")));
		assertEquals(List.of(LATE, EARLY_LEAVE), EVALUATOR.incidentsOf(OFFICE, at("2026-12-14T10:00"), at("2026-12-14T15:00")));
	}

	@Test
	void each_half_of_a_split_shift_is_its_own_slot() {
		assertEquals(List.of(), EVALUATOR.incidentsOf(RESTAURANT, at("2026-12-14T08:00"), at("2026-12-14T13:00")));
		assertEquals(List.of(LATE), EVALUATOR.incidentsOf(RESTAURANT, at("2026-12-14T15:20"), at("2026-12-14T18:00")));
	}

	@Test
	void night_shift_ends_the_next_day() {
		assertEquals(List.of(), EVALUATOR.incidentsOf(HOSPITAL, at("2026-12-14T21:55"), at("2026-12-15T06:00")));
		assertEquals(List.of(EARLY_LEAVE), EVALUATOR.incidentsOf(HOSPITAL, at("2026-12-14T22:00"), at("2026-12-15T04:00")));
	}

	@Test
	void outside_any_slot_or_without_checkout() {
		assertEquals(List.of(OUT_OF_SCHEDULE), EVALUATOR.incidentsOf(OFFICE, at("2026-12-15T09:00"), at("2026-12-15T17:00")));
		assertEquals(List.of(NO_CHECKOUT), EVALUATOR.incidentsOf(OFFICE, at("2026-12-14T09:00"), null));
	}

	private static LocalDateTime at(String timestamp) {
		return LocalDateTime.parse(timestamp);
	}
}

package reivajh06.shiftshaper;

import org.junit.jupiter.api.Test;
import reivajh06.shiftshaper.architecture.domain.model.RegistrationToken;
import reivajh06.shiftshaper.architecture.domain.model.Role;
import reivajh06.shiftshaper.architecture.domain.model.schedule.Schedule;
import reivajh06.shiftshaper.architecture.domain.model.schedule.Shift;
import reivajh06.shiftshaper.architecture.domain.model.schedule.TimeSlot;
import reivajh06.shiftshaper.architecture.domain.model.schedule.WorkDay;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static java.time.DayOfWeek.*;
import static org.junit.jupiter.api.Assertions.*;

class DomainTest {

	// the three schedule types the assignment requires
	private static final Schedule OFFICE = week(List.of(MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY),
			Shift.continuous(slot("09:00", 8)));
	private static final Schedule RESTAURANT = week(List.of(TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY),
			Shift.split(slot("10:00", 4), slot("17:00", 4)));
	private static final Schedule HOSPITAL = week(List.of(MONDAY, WEDNESDAY, FRIDAY),
			Shift.continuous(slot("22:00", 8)));

	@Test
	void weekly_hours_add_up_for_every_schedule_type() {
		assertEquals(40, OFFICE.hoursWeeklyWorked());
		assertEquals(40, RESTAURANT.hoursWeeklyWorked()); // split: both slots count
		assertEquals(24, HOSPITAL.hoursWeeklyWorked());
	}

	@Test
	void night_slot_ends_the_next_morning() {
		assertEquals(LocalTime.of(6, 0), slot("22:00", 8).end());
	}

	@Test
	void work_day_lookup_is_empty_on_days_off() {
		assertTrue(OFFICE.workDay(MONDAY).isPresent());
		assertTrue(OFFICE.workDay(SUNDAY).isEmpty());
		assertEquals(List.of(MONDAY, WEDNESDAY, FRIDAY), HOSPITAL.daysWorked());
	}

	@Test
	void schedule_is_immutable_after_creation() {
		List<WorkDay> days = new ArrayList<>(OFFICE.workDays());
		Schedule schedule = new Schedule(days);
		days.clear();
		assertEquals(5, schedule.workDays().size());
		assertThrows(UnsupportedOperationException.class, () -> schedule.workDays().clear());
	}

	@Test
	void role_names_are_case_insensitive() {
		assertEquals(new Role("cook"), new Role("COOK"));
	}

	@Test
	void registration_token_expires_after_thirty_minutes() {
		assertFalse(new RegistrationToken("t", LocalDateTime.now().minusMinutes(29)).isExpired());
		assertTrue(new RegistrationToken("t", LocalDateTime.now().minusMinutes(31)).isExpired());
	}

	private static TimeSlot slot(String start, int hours) {
		return new TimeSlot(LocalTime.parse(start), Duration.ofHours(hours));
	}

	private static Schedule week(List<DayOfWeek> days, Shift shift) {
		return new Schedule(days.stream().map(d -> new WorkDay(d, List.of(shift))).toList());
	}
}

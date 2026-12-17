package reivajh06.shiftshaper.manager;

import org.junit.jupiter.api.Test;
import reivajh06.shiftshaper.architecture.domain.model.*;
import reivajh06.shiftshaper.architecture.domain.model.schedule.Schedule;
import reivajh06.shiftshaper.architecture.domain.model.schedule.Shift;
import reivajh06.shiftshaper.architecture.domain.model.schedule.TimeSlot;
import reivajh06.shiftshaper.architecture.domain.model.schedule.WorkDay;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;

import java.lang.reflect.Proxy;
import java.time.*;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static reivajh06.shiftshaper.manager.AssistanceStatus.*;

class EmployeeStatusEvaluatorTest {

	// 2026-12-15 is a Tuesday; tolerance is 10 min
	private static final Employee DAY = employee(DayOfWeek.TUESDAY, "09:00", 8);   // Tue 09:00–17:00
	private static final Employee NIGHT = employee(DayOfWeek.MONDAY, "22:00", 8);  // Mon 22:00 – Tue 06:00

	@Test
	void day_shift_timeline() {
		assertEquals(OFF, status(DAY, "2026-12-15T08:00", null));
		assertEquals(UPCOMING, status(DAY, "2026-12-15T08:55", null));
		assertEquals(UPCOMING, status(DAY, "2026-12-15T09:05", null));         // grace period
		assertEquals(ABSENT, status(DAY, "2026-12-15T09:30", null));
		assertEquals(PRESENT, status(DAY, "2026-12-15T09:30", in("2026-12-15T08:58")));
		assertEquals(LATE, status(DAY, "2026-12-15T09:30", in("2026-12-15T09:20")));
		assertEquals(LEFT_EARLY, status(DAY, "2026-12-15T12:00", out("2026-12-15T11:00")));
		assertEquals(LEFT_EARLY, status(DAY, "2026-12-15T17:30", out("2026-12-15T16:00")));
		assertEquals(PRESENT, status(DAY, "2026-12-15T17:05", in("2026-12-15T08:58"))); // checkout gap
		assertEquals(CHECKOUT_PENDING, status(DAY, "2026-12-15T17:30", in("2026-12-15T08:58")));
		assertEquals(DONE, status(DAY, "2026-12-15T17:30", out("2026-12-15T17:02")));
		assertEquals(ABSENT, status(DAY, "2026-12-15T20:00", null));            // no-show stays visible all day
		assertEquals(OFF, status(DAY, "2026-12-16T12:00", out("2026-12-15T17:02"))); // Wednesday: no shift
	}

	@Test
	void night_shift_runs_into_next_day() {
		assertEquals(PRESENT, status(NIGHT, "2026-12-15T03:00", in("2026-12-14T21:55")));
		assertEquals(ABSENT, status(NIGHT, "2026-12-15T03:00", null));
		assertEquals(CHECKOUT_PENDING, status(NIGHT, "2026-12-15T07:00", in("2026-12-14T21:55")));
		assertEquals(UPCOMING, status(NIGHT, "2026-12-21T21:55", out("2026-12-15T06:01"))); // next Monday
	}

	@Test
	void clocked_in_outside_any_shift_is_present() {
		assertEquals(PRESENT, status(DAY, "2026-12-16T12:00", in("2026-12-16T11:00")));
	}

	private static AssistanceStatus status(Employee employee, String now, ClockIn last) {
		Clock clock = Clock.fixed(LocalDateTime.parse(now).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
		return new EmployeeStatusEvaluator(lastClockIs(last), new AssistanceTolerance(Duration.ofMinutes(10)), clock).statusOf(employee);
	}

	private static ManagementDatabase lastClockIs(ClockIn last) {
		return (ManagementDatabase) Proxy.newProxyInstance(ManagementDatabase.class.getClassLoader(), new Class<?>[]{ManagementDatabase.class},
				(proxy, method, args) -> {
					if (method.getName().equals("lastClockInOf")) return Optional.ofNullable(last);
					throw new UnsupportedOperationException(method.getName());
				});
	}

	private static ClockIn in(String at) {
		return new ClockIn(UUID.randomUUID(), UUID.randomUUID(), ClockInType.IN, at, Origin.WEB);
	}

	private static ClockIn out(String at) {
		return new ClockIn(UUID.randomUUID(), UUID.randomUUID(), ClockInType.OUT, at, Origin.WEB);
	}

	private static Employee employee(DayOfWeek day, String start, int hours) {
		Schedule schedule = new Schedule(List.of(new WorkDay(day, List.of(Shift.continuous(new TimeSlot(LocalTime.parse(start), Duration.ofHours(hours)))))));
		return new Employee(UUID.randomUUID(), "Test", new Role("tester"), null, schedule, new Department("QA"));
	}
}

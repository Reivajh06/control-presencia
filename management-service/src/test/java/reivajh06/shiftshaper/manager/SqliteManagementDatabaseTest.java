package reivajh06.shiftshaper.manager;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reivajh06.shiftshaper.architecture.domain.model.*;
import reivajh06.shiftshaper.architecture.domain.model.schedule.Schedule;
import reivajh06.shiftshaper.architecture.domain.model.schedule.Shift;
import reivajh06.shiftshaper.architecture.domain.model.schedule.TimeSlot;
import reivajh06.shiftshaper.architecture.domain.model.schedule.WorkDay;
import reivajh06.shiftshaper.infrastructure.JsonHandler;
import reivajh06.shiftshaper.manager.database.SqliteManagementDatabase;

import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SqliteManagementDatabaseTest {

	@TempDir Path dir;

	private SqliteManagementDatabase open() {
		SqliteManagementDatabase db = SqliteManagementDatabase.connect(dir.resolve("management.db").toString());
		db.init();
		db.registerRole(new Role("cook"));
		return db;
	}

	@Test
	void employees_are_upserted_with_their_schedule() throws Exception {
		try (SqliteManagementDatabase db = open()) {
			Employee ana = employee("Ana", null);
			db.registerEmployee(ana);
			db.registerEmployee(new Employee(ana.id(), "Ana Torres", ana.role(), ana.contract(), ana.schedule(), null));
			assertEquals(1, db.employees().size());
			Employee stored = db.employee(ana.id()).orElseThrow();
			assertEquals("Ana Torres", stored.name());
			assertEquals(JsonHandler.serialize(ana.schedule()), JsonHandler.serialize(stored.schedule()));
		}
	}

	@Test
	void latest_clock_in_is_the_newest_by_time_not_by_insertion() throws Exception {
		try (SqliteManagementDatabase db = open()) {
			Employee ana = employee("Ana", null);
			db.registerEmployee(ana);
			db.registerClockIn(clockIn(ana, ClockInType.OUT, "2026-12-15T17:00:05.123"));
			db.registerClockIn(clockIn(ana, ClockInType.IN, "2026-12-15T09:00")); // inserted later, but older
			assertEquals(ClockInType.OUT, db.lastClockInOf(ana.id()).orElseThrow().type());
			assertTrue(db.lastClockInOf(UUID.randomUUID()).isEmpty());
		}
	}

	@Test
	void clock_ins_need_an_existing_employee_and_are_deleted_with_it() throws Exception {
		try (SqliteManagementDatabase db = open()) {
			assertThrows(RuntimeException.class, () -> db.registerClockIn(clockIn(employee("Ghost", null), ClockInType.IN, "2026-12-15T09:00")));
			Employee ana = employee("Ana", null);
			db.registerEmployee(ana);
			db.registerClockIn(clockIn(ana, ClockInType.IN, "2026-12-15T09:00"));
			db.removeEmployee(ana.id());
			assertTrue(db.clockInsOf(ana.id()).isEmpty());
		}
	}

	@Test
	void a_role_in_use_cannot_be_deleted_but_a_department_can() throws Exception {
		try (SqliteManagementDatabase db = open()) {
			db.registerDepartment(new Department("Kitchen"));
			Employee ana = employee("Ana", new Department("Kitchen"));
			db.registerEmployee(ana);
			assertThrows(RuntimeException.class, () -> db.removeRole(new Role("cook")));
			db.removeDepartment(new Department("Kitchen"));
			assertNull(db.employee(ana.id()).orElseThrow().department(), "employee stays, without department");
		}
	}

	@Test
	void data_survives_a_restart() throws Exception {
		Employee ana = employee("Ana", null);
		try (SqliteManagementDatabase db = open()) {
			db.registerEmployee(ana);
			db.registerClockIn(clockIn(ana, ClockInType.IN, "2026-12-15T09:00"));
		}
		try (SqliteManagementDatabase reopened = SqliteManagementDatabase.connect(dir.resolve("management.db").toString())) {
			reopened.init();
			assertEquals("Ana", reopened.employee(ana.id()).orElseThrow().name());
			assertEquals(1, reopened.clockInsOf(ana.id()).size());
		}
	}

	static Employee employee(String name, Department department) {
		Schedule schedule = new Schedule(List.of(new WorkDay(DayOfWeek.MONDAY,
				List.of(Shift.continuous(new TimeSlot(LocalTime.of(9, 0), Duration.ofHours(8)))))));
		Contract contract = new Contract(LocalDateTime.of(2026, 1, 1, 0, 0), LocalDateTime.of(2027, 1, 1, 0, 0), 22);
		return new Employee(UUID.randomUUID(), name, new Role("cook"), contract, schedule, department);
	}

	private static ClockIn clockIn(Employee employee, ClockInType type, String at) {
		return new ClockIn(UUID.randomUUID(), employee.id(), type, at, Origin.WEB);
	}
}

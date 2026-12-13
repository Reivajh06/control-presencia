package reivajh06.shiftshaper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reivajh06.shiftshaper.adapters.JsonDatalake;
import reivajh06.shiftshaper.adapters.SqliteDatabase;
import reivajh06.shiftshaper.domain.model.*;
import reivajh06.shiftshaper.domain.model.schedule.Schedule;
import reivajh06.shiftshaper.domain.model.schedule.Shift;
import reivajh06.shiftshaper.domain.model.schedule.TimeSlot;
import reivajh06.shiftshaper.domain.model.schedule.WorkDay;
import reivajh06.shiftshaper.ports.EventType;

import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ShiftShaperIntegrationTest {

	@TempDir
	Path tempDir;

	private SqliteDatabase database;
	private JsonDatalake datalake;

	@BeforeEach
	void setUp() {
		database = SqliteDatabase.connect(tempDir.resolve("test.db").toString());
		database.init();
		datalake = new JsonDatalake(tempDir.resolve("datalake").toString());
		ShiftShaper.databaseUsed(database);
		ShiftShaper.datalakeUsed(datalake);
	}

	@AfterEach
	void tearDown() throws Exception {
		if (database != null) database.close();
	}

	@Test
	void registersAndRemovesEmployeeAndPublishesEventsToDatalake() {
		Role role = new Role("Developer");
		Department department = new Department("Engineering");

		ShiftShaper.registerRole(role);
		database.registerDepartment(department);

		assertTrue(ShiftShaper.roleExists(role));
		assertTrue(database.departmentExists(department));

		Schedule schedule = new Schedule(List.of(
				new WorkDay(DayOfWeek.MONDAY, List.of(
						Shift.continuous(new TimeSlot(LocalTime.of(8, 0), Duration.ofHours(7)))
				)),
				new WorkDay(DayOfWeek.TUESDAY, List.of(
						Shift.split(
								new TimeSlot(LocalTime.of(8, 0), Duration.ofHours(5)),
								new TimeSlot(LocalTime.of(15, 0), Duration.ofHours(3))
						)
				))
		));

		UUID employeeId = UUID.randomUUID();
		Account account = new Account("alice", UUID.randomUUID(), AccountRole.EMPLOYEE);
		Employee employee = new Employee(
				employeeId,
				"Alice Smith",
				role,
				new Contract(LocalDateTime.of(2026, 1, 1, 0, 0), LocalDateTime.of(2027, 1, 1, 0, 0), 22),
				schedule,
				department
		);

		ShiftShaper.registerEmployee(account, employee);

		assertTrue(ShiftShaper.existsEmployee(employee));
		Optional<Employee> loaded = ShiftShaper.employee(employeeId);
		assertTrue(loaded.isPresent());
		assertEquals("Alice Smith", loaded.get().name());
		assertEquals(role, loaded.get().role());
		assertEquals(department, loaded.get().department());
		assertEquals(2, loaded.get().schedule().workDays().size());

		ShiftShaper.removeEmployee(employeeId);
		assertFalse(ShiftShaper.existsEmployee(employee));
		assertTrue(ShiftShaper.employee(employeeId).isEmpty());

		ShiftShaper.removeRole(role);
		assertFalse(ShiftShaper.roleExists(role));

		assertEquals(1, datalake.readEvents(EventType.ROLE_REGISTRATION).size());
		assertEquals(1, datalake.readEvents(EventType.ACCOUNT_REGISTRATION).size());
		assertEquals(1, datalake.readEvents(EventType.EMPLOYEE_REGISTRATION).size());
		assertEquals(1, datalake.readEvents(EventType.EMPLOYEE_REMOVAL).size());
		assertEquals(1, datalake.readEvents(EventType.ROLE_REMOVAL).size());
	}
}

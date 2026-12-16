package reivajh06.shiftshaper.manager;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reivajh06.shiftshaper.FakeContext;
import reivajh06.shiftshaper.RecordingBroker;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.infrastructure.http.EndpointHandler;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.manager.database.SqliteManagementDatabase;
import reivajh06.shiftshaper.manager.operators.delete.DeleteEmployee;
import reivajh06.shiftshaper.manager.operators.delete.DeleteRole;
import reivajh06.shiftshaper.manager.operators.get.GetAssistanceTolerance;
import reivajh06.shiftshaper.manager.operators.get.GetEmployeeAssistance;
import reivajh06.shiftshaper.manager.operators.get.GetEmployeesStatus;
import reivajh06.shiftshaper.manager.operators.post.*;

import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static reivajh06.shiftshaper.infrastructure.http.HttpStatus.*;

class ManagementEndpointsTest {

	private static final String OFFICE_WEEK = """
			{"workDays":[{"day":"MONDAY","shifts":[{"timeSlots":[{"start":"09:00","duration":"PT8H"}]}]}]}""";

	@TempDir Path dir;
	private SqliteManagementDatabase db;
	private final RecordingBroker broker = new RecordingBroker();
	private final AssistanceTolerance tolerance = new AssistanceTolerance();

	@BeforeEach
	void setUp() {
		db = SqliteManagementDatabase.connect(dir.resolve("management.db").toString());
		db.init();
		call(new CreateRole(db, broker), new FakeContext().path("role_name", "cook"));
		call(new CreateDepartment(db, broker), new FakeContext().path("department_name", "Kitchen"));
	}

	@AfterEach
	void tearDown() throws Exception {
		db.close();
	}

	// ---------- clock-in: the error cases the assignment lists ----------

	@Test
	void clock_in_then_out_is_recorded_and_published() {
		String id = assign(OFFICE_WEEK);
		assertNull(clock(id, "IN").status);
		assertEquals("{\"checkedIn\":true", assistance(id).response.substring(0, 17));
		assertNull(clock(id, "OUT").status);
		assertTrue(assistance(id).response.startsWith("{\"checkedIn\":false"));
		assertEquals(2, broker.types().stream().filter(EventType.CLOCK_IN::equals).count());
	}

	@Test
	void clock_in_for_unknown_person_is_a_404() {
		assertEquals(NOT_FOUND, clock(UUID.randomUUID().toString(), "IN").status);
	}

	@Test
	void duplicate_clock_in_is_rejected() {
		String id = assign(OFFICE_WEEK);
		clock(id, "IN");
		assertEquals(BAD_REQUEST, clock(id, "IN").status);
		clock(id, "OUT");
		assertEquals(BAD_REQUEST, clock(id, "OUT").status);
	}

	@Test
	void clock_out_without_clock_in_is_rejected() {
		assertEquals(BAD_REQUEST, clock(assign(OFFICE_WEEK), "OUT").status);
	}

	@Test
	void clock_in_without_an_assigned_schedule_is_rejected() {
		assertEquals(BAD_REQUEST, clock(assign("{\"workDays\":[]}"), "IN").status);
	}

	@Test
	void clock_in_with_malformed_id_or_body_is_a_400() {
		assertEquals(BAD_REQUEST, clock("not-a-uuid", "IN").status);
		assertEquals(BAD_REQUEST, call(new RegisterClockIn(db, broker), new FakeContext().path("employee_id", assign(OFFICE_WEEK))).status);
	}

	// ---------- employees ----------

	@Test
	void assigning_twice_updates_instead_of_duplicating() {
		String id = assign(OFFICE_WEEK);
		call(new AssignEmployee(db, broker), new FakeContext().path("account_id", id).body(employeeJson("Ana Torres", "cook", OFFICE_WEEK)));
		assertEquals(1, db.employees().size());
		assertEquals("Ana Torres", db.employee(UUID.fromString(id)).orElseThrow().name());
	}

	@Test
	void assigning_an_unknown_role_is_a_client_error() {
		FakeContext ctx = call(new AssignEmployee(db, broker), new FakeContext().path("account_id", UUID.randomUUID().toString()).body(employeeJson("Ana", "astronaut", OFFICE_WEEK)));
		assertNotNull(ctx.status);
		assertTrue(ctx.status.name().matches("BAD_REQUEST|NOT_FOUND|CONFLICT"), "was " + ctx.status);
	}

	@Test
	void deleting_an_employee_removes_their_clock_ins_and_tells_registration() {
		String id = assign(OFFICE_WEEK);
		clock(id, "IN");
		assertNull(call(new DeleteEmployee(db, broker), new FakeContext().path("employee_id", id)).status);
		assertTrue(db.clockInsOf(UUID.fromString(id)).isEmpty());
		assertEquals(EventType.EMPLOYEE_REMOVAL, broker.published.getLast().type());
		assertEquals(NOT_FOUND, call(new DeleteEmployee(db, broker), new FakeContext().path("employee_id", id)).status);
	}

	// ---------- roles ----------

	@Test
	void duplicate_role_is_a_conflict_and_unknown_role_a_404() {
		assertEquals(CONFLICT, call(new CreateRole(db, broker), new FakeContext().path("role_name", "COOK")).status);
		assertEquals(NOT_FOUND, call(new DeleteRole(db, broker), new FakeContext().path("role_name", "pilot")).status);
	}

	@Test
	void deleting_a_role_still_in_use_is_a_conflict() {
		assign(OFFICE_WEEK);
		assertEquals(CONFLICT, call(new DeleteRole(db, broker), new FakeContext().path("role_name", "cook")).status);
	}

	// ---------- tolerance and status ----------

	@Test
	void tolerance_must_be_positive_and_changes_are_published() {
		assertEquals(BAD_REQUEST, call(new ModifyAssistanceTolerance(broker, tolerance), new FakeContext().body("{\"toleranceMinutes\":0}")).status);
		assertNull(call(new ModifyAssistanceTolerance(broker, tolerance), new FakeContext().body("{\"toleranceMinutes\":15}")).status);
		assertEquals("{\"toleranceMinutes\":15}", call(new GetAssistanceTolerance(tolerance), new FakeContext()).response);
		assertEquals(EventType.TOLERANCE_CHANGED, broker.published.getLast().type());
	}

	@Test
	void status_endpoint_reports_every_employee() {
		String a = assign(OFFICE_WEEK), b = assign(OFFICE_WEEK);
		FakeContext ctx = call(new GetEmployeesStatus(db, tolerance), new FakeContext());
		assertEquals(OK, ctx.status);
		assertTrue(ctx.response.contains(a) && ctx.response.contains(b), ctx.response);
	}

	@Test
	void status_endpoint_survives_an_employee_without_schedule() {
		call(new AssignEmployee(db, broker), new FakeContext().path("account_id", UUID.randomUUID().toString())
				.body("{\"name\":\"Ana\",\"role\":{\"name\":\"cook\"}}"));
		assertEquals(OK, call(new GetEmployeesStatus(db, tolerance), new FakeContext()).status);
	}

	@Test
	void assistance_of_unknown_person_is_a_404_and_of_a_newcomer_is_not_checked_in() {
		assertEquals(NOT_FOUND, assistance(UUID.randomUUID().toString()).status);
		assertTrue(assistance(assign(OFFICE_WEEK)).response.startsWith("{\"checkedIn\":false"));
	}

	// ---------- helpers ----------

	private String assign(String scheduleJson) {
		String id = UUID.randomUUID().toString();
		call(new AssignEmployee(db, broker), new FakeContext().path("account_id", id).body(employeeJson("Ana", "cook", scheduleJson)));
		return id;
	}

	private static String employeeJson(String name, String role, String scheduleJson) {
		return """
				{"name":"%s","role":{"name":"%s"},"department":{"name":"Kitchen"},
				 "contract":{"start":"2026-01-01T00:00","end":"2027-01-01T00:00","freeDaysAllowance":22},
				 "schedule":%s}""".formatted(name, role, scheduleJson);
	}

	private FakeContext clock(String id, String type) {
		return call(new RegisterClockIn(db, broker), new FakeContext().path("employee_id", id).body("{\"type\":\"%s\",\"origin\":\"WEB\"}".formatted(type)));
	}

	private FakeContext assistance(String id) {
		return call(new GetEmployeeAssistance(db), new FakeContext().path("employee_id", id));
	}

	private static <I, O> FakeContext call(EndpointOperator<I, O> operator, FakeContext ctx) {
		EndpointHandler.of(operator).handle(ctx);
		return ctx;
	}
}

package reivajh06.shiftshaper.manager;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reivajh06.shiftshaper.FakeContext;
import reivajh06.shiftshaper.RecordingBroker;
import reivajh06.shiftshaper.architecture.domain.model.Department;
import reivajh06.shiftshaper.architecture.domain.model.Role;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.infrastructure.http.EndpointHandler;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.manager.database.SqliteManagementDatabase;
import reivajh06.shiftshaper.manager.operators.delete.*;
import reivajh06.shiftshaper.manager.operators.get.*;
import reivajh06.shiftshaper.manager.operators.post.*;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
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
	// Fixed "now" inside the test contract (2026-01-01 to 2027-01-01), so tests don't depend on the real date
	private Clock now = at("2026-06-15T10:00:00Z");

	@BeforeEach
	void setUp() {
		db = SqliteManagementDatabase.connect(dir.resolve("management.db").toString());
		db.init();
		call(new CreateRoleOperator(db, broker), new FakeContext().path("role_name", "cook"));
		call(new CreateDepartmentOperator(db, broker), new FakeContext().path("department_name", "Kitchen"));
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
		assertEquals(BAD_REQUEST, call(new RegisterClockInOperator(db, broker, now), new FakeContext().path("employee_id", assign(OFFICE_WEEK))).status);
	}

	@Test
	void clock_in_outside_the_contract_period_is_rejected() {
		String id = assign(OFFICE_WEEK);
		now = at("2025-12-31T23:59:00Z");
		assertEquals(BAD_REQUEST, clock(id, "IN").status, "before contract start");
		now = at("2027-01-01T00:01:00Z");
		assertEquals(BAD_REQUEST, clock(id, "IN").status, "after contract end");
		assertTrue(db.clockInsOf(UUID.fromString(id)).isEmpty());
		now = at("2026-01-01T00:00:00Z");
		assertNull(clock(id, "IN").status, "exactly on contract start is allowed");
	}

	// ---------- employees ----------

	@Test
	void assigning_twice_updates_instead_of_duplicating() {
		String id = assign(OFFICE_WEEK);
		call(new AssignEmployeeOperator(db, broker), new FakeContext().path("account_id", id).body(employeeJson("Ana Torres", "cook", OFFICE_WEEK)));
		assertEquals(1, db.employees().size());
		assertEquals("Ana Torres", db.employee(UUID.fromString(id)).orElseThrow().name());
	}

	@Test
	void assigning_an_unknown_role_is_a_client_error() {
		FakeContext ctx = call(new AssignEmployeeOperator(db, broker), new FakeContext().path("account_id", UUID.randomUUID().toString()).body(employeeJson("Ana", "astronaut", OFFICE_WEEK)));
		assertNotNull(ctx.status);
		assertTrue(ctx.status.name().matches("BAD_REQUEST|NOT_FOUND|CONFLICT"), "was " + ctx.status);
	}

	@Test
	void deleting_an_employee_removes_their_clock_ins_and_tells_registration() {
		String id = assign(OFFICE_WEEK);
		clock(id, "IN");
		assertNull(call(new DeleteEmployeeOperator(db, broker), new FakeContext().path("employee_id", id)).status);
		assertTrue(db.clockInsOf(UUID.fromString(id)).isEmpty());
		assertEquals(EventType.EMPLOYEE_REMOVAL, broker.published.getLast().type());
		assertEquals(NOT_FOUND, call(new DeleteEmployeeOperator(db, broker), new FakeContext().path("employee_id", id)).status);
	}

	// ---------- roles ----------

	@Test
	void duplicate_role_is_a_conflict_and_unknown_role_a_404() {
		assertEquals(CONFLICT, call(new CreateRoleOperator(db, broker), new FakeContext().path("role_name", "COOK")).status);
		assertEquals(NOT_FOUND, call(new DeleteRoleOperator(db, broker), new FakeContext().path("role_name", "pilot")).status);
	}

	@Test
	void deleting_a_role_still_in_use_is_a_conflict() {
		assign(OFFICE_WEEK);
		assertEquals(CONFLICT, call(new DeleteRoleOperator(db, broker), new FakeContext().path("role_name", "cook")).status);
	}

	// ---------- tolerance and status ----------

	@Test
	void tolerance_must_be_positive_and_changes_are_published() {
		assertEquals(BAD_REQUEST, call(new ModifyAssistanceToleranceOperator(tolerance, broker), new FakeContext().body("{\"toleranceMinutes\":0}")).status);
		assertNull(call(new ModifyAssistanceToleranceOperator(tolerance, broker), new FakeContext().body("{\"toleranceMinutes\":15}")).status);
		assertEquals("{\"toleranceMinutes\":15}", call(new GetAssistanceToleranceOperator(tolerance), new FakeContext()).response);
		assertEquals(EventType.TOLERANCE_CHANGED, broker.published.getLast().type());
	}

	@Test
	void status_endpoint_reports_every_employee() {
		String a = assign(OFFICE_WEEK), b = assign(OFFICE_WEEK);
		FakeContext ctx = call(new GetEmployeesStatusOperator(db, tolerance), new FakeContext());
		assertEquals(OK, ctx.status);
		assertTrue(ctx.response.contains(a) && ctx.response.contains(b), ctx.response);
	}

	@Test
	void assistance_of_unknown_person_is_a_404_and_of_a_newcomer_is_not_checked_in() {
		assertEquals(NOT_FOUND, assistance(UUID.randomUUID().toString()).status);
		assertTrue(assistance(assign(OFFICE_WEEK)).response.startsWith("{\"checkedIn\":false"));
	}

	// ---------- assignment: incomplete or invalid data ----------

	@Test
	void assignment_is_published_and_listed_with_its_schedule() {
		String id = assign(OFFICE_WEEK);
		assertEquals(EventType.EMPLOYEE_REGISTRATION, broker.published.getLast().type());
		String list = call(new GetEmployeesOperator(db), new FakeContext()).response;
		assertTrue(list.contains(id) && list.contains("\"start\":\"09:00\""), list);
	}

	@Test
	void assigning_without_a_schedule_is_rejected() {
		assertEquals(BAD_REQUEST, assignRaw(UUID.randomUUID().toString(),
				"{\"contract\":{\"start\":\"2026-01-01T00:00\",\"end\":\"2027-01-01T00:00\",\"freeDaysAllowance\":22},\"name\":\"Ana\",\"role\":{\"name\":\"cook\"},\"department\":{\"name\":\"Kitchen\"}}").status);
		assertTrue(db.employees().isEmpty());
	}

	@Test
	void assigning_without_a_department_is_allowed() {
		String id = UUID.randomUUID().toString();
		FakeContext ctx = assignRaw(id, "{\"contract\":{\"start\":\"2026-01-01T00:00\",\"end\":\"2027-01-01T00:00\",\"freeDaysAllowance\":22},\"name\":\"Ana\",\"role\":{\"name\":\"cook\"},\"schedule\":%s}".formatted(OFFICE_WEEK));
		assertNull(ctx.status, "was " + ctx.status + " " + ctx.response);
		assertNull(db.employee(UUID.fromString(id)).orElseThrow().department());
	}

	@Test
	void assigning_an_unknown_department_is_a_404() {
		FakeContext ctx = assignRaw(UUID.randomUUID().toString(), employeeJson("Ana", "cook", OFFICE_WEEK).replace("Kitchen", "Moon base"));
		assertEquals(NOT_FOUND, ctx.status);
		assertTrue(ctx.response.contains("Moon base"), ctx.response);
	}

	@Test
	void assigning_with_missing_fields_is_a_400() {
		String id = UUID.randomUUID().toString();
		assertEquals(BAD_REQUEST, assignRaw(id, null).status, "no body");
		assertEquals(BAD_REQUEST, assignRaw(id, "{\"contract\":{\"start\":\"2026-01-01T00:00\",\"end\":\"2027-01-01T00:00\",\"freeDaysAllowance\":22},\"name\":\"Ana\",\"schedule\":%s}".formatted(OFFICE_WEEK)).status, "no role");
		assertEquals(BAD_REQUEST, assignRaw(id, "{\"contract\":{\"start\":\"2026-01-01T00:00\",\"end\":\"2027-01-01T00:00\",\"freeDaysAllowance\":22},\"role\":{\"name\":\"cook\"},\"schedule\":%s}".formatted(OFFICE_WEEK)).status, "no name");
		assertEquals(BAD_REQUEST, assignRaw(id, employeeJson("Ana", "cook", OFFICE_WEEK).replaceAll("\"contract\":\\{[^}]*},", "")).status, "no contract");
		assertTrue(db.employees().isEmpty());
	}

	@Test
	void malformed_ids_are_a_400_everywhere() {
		assertEquals(BAD_REQUEST, assignRaw("not-a-uuid", employeeJson("Ana", "cook", OFFICE_WEEK)).status, "assign");
		assertEquals(BAD_REQUEST, call(new DeleteEmployeeOperator(db, broker), new FakeContext().path("employee_id", "not-a-uuid")).status, "delete");
		assertEquals(BAD_REQUEST, assistance("not-a-uuid").status, "assistance");
	}

	// ---------- clock-in: incomplete data ----------

	@Test
	void clock_in_with_unknown_type_or_no_origin_is_a_400() {
		String id = assign(OFFICE_WEEK);
		assertEquals(BAD_REQUEST, call(new RegisterClockInOperator(db, broker, now), new FakeContext().path("employee_id", id).body("{\"type\":\"SIDEWAYS\",\"origin\":\"WEB\"}")).status, "unknown type");
		assertEquals(BAD_REQUEST, call(new RegisterClockInOperator(db, broker, now), new FakeContext().path("employee_id", id).body("{\"type\":\"IN\"}")).status, "no origin");
		assertTrue(db.clockInsOf(UUID.fromString(id)).isEmpty());
	}

	// ---------- departments ----------

	@Test
	void departments_are_listed_and_creation_is_published() {
		assertEquals(EventType.DEPARTMENT_REGISTRATION, broker.published.getLast().type());
		assertTrue(call(new GetDepartmentsOperator(db), new FakeContext()).response.contains("\"name\":\"Kitchen\""));
	}

	@Test
	void duplicate_department_is_a_conflict_and_unknown_one_a_404() {
		FakeContext dup = call(new CreateDepartmentOperator(db, broker), new FakeContext().path("department_name", "Kitchen"));
		assertEquals(CONFLICT, dup.status);
		assertTrue(dup.response.contains("Department"), "message should name a department: " + dup.response);
		assertEquals(NOT_FOUND, call(new DeleteDepartmentOperator(db, broker), new FakeContext().path("department_name", "Moon base")).status);
	}

	@Test
	void deleting_a_department_keeps_its_employees_without_one() {
		String id = assign(OFFICE_WEEK);
		assertNull(call(new DeleteDepartmentOperator(db, broker), new FakeContext().path("department_name", "Kitchen")).status);
		assertEquals(EventType.DEPARTMENT_REMOVAL, broker.published.getLast().type());
		assertNull(db.employee(UUID.fromString(id)).orElseThrow().department());
		assertFalse(call(new GetDepartmentsOperator(db), new FakeContext()).response.contains("Kitchen"));
	}

	@Test
	void department_names_compare_ignoring_case_but_keep_their_spelling() {
		assertEquals(CONFLICT, call(new CreateDepartmentOperator(db, broker), new FakeContext().path("department_name", "KITCHEN")).status);
		String id = UUID.randomUUID().toString();
		assertNull(assignRaw(id, employeeJson("Ana", "cook", OFFICE_WEEK).replace("Kitchen", "kitchen")).status);
		assertEquals("Kitchen", db.employee(UUID.fromString(id)).orElseThrow().department().name());
		assertTrue(call(new GetEmployeesOperator(db), new FakeContext()).response.contains("\"name\":\"Kitchen\""));
	}

	@Test
	void deleting_a_department_in_another_case_removes_it_and_publishes_its_stored_name() {
		String id = assign(OFFICE_WEEK);
		assertNull(call(new DeleteDepartmentOperator(db, broker), new FakeContext().path("department_name", "kitchen")).status);
		assertEquals("Kitchen", broker.published.getLast().contentAs(Department.class).name());
		assertTrue(db.departments().isEmpty());
		assertNull(db.employee(UUID.fromString(id)).orElseThrow().department(), "ON DELETE SET NULL still applies");
	}

	// ---------- roles ----------

	@Test
	void role_names_compare_ignoring_case_but_keep_their_spelling() {
		assertNull(call(new CreateRoleOperator(db, broker), new FakeContext().path("role_name", "Head Chef")).status);
		assertEquals(CONFLICT, call(new CreateRoleOperator(db, broker), new FakeContext().path("role_name", "HEAD CHEF")).status);
		String id = UUID.randomUUID().toString();
		assertNull(assignRaw(id, employeeJson("Ana", "head chef", OFFICE_WEEK)).status);
		assertEquals("Head Chef", db.employee(UUID.fromString(id)).orElseThrow().role().name());
		assertEquals(CONFLICT, call(new DeleteRoleOperator(db, broker), new FakeContext().path("role_name", "HEAD chef")).status, "still in use in another case");
	}

	@Test
	void deleting_a_role_in_another_case_publishes_its_stored_name() {
		call(new CreateRoleOperator(db, broker), new FakeContext().path("role_name", "Waiter"));
		assertNull(call(new DeleteRoleOperator(db, broker), new FakeContext().path("role_name", "waiter")).status);
		assertEquals("Waiter", broker.published.getLast().contentAs(Role.class).name());
		assertTrue(db.role("Waiter").isEmpty());
	}

	@Test
	void roles_are_listed_and_an_unused_one_can_be_deleted() {
		assertTrue(call(new GetRolesOperator(db), new FakeContext()).response.contains("\"name\":\"cook\""));
		assertNull(call(new DeleteRoleOperator(db, broker), new FakeContext().path("role_name", "cook")).status);
		assertEquals(EventType.ROLE_REMOVAL, broker.published.getLast().type());
		assertTrue(db.roles().isEmpty());
	}

	@Test
	void tolerance_defaults_to_ten_minutes() {
		assertEquals("{\"toleranceMinutes\":10}", call(new GetAssistanceToleranceOperator(tolerance), new FakeContext()).response);
	}

	// ---------- schedule templates ----------

	@Test
	void templates_start_empty() {
		assertEquals("{\"templates\":[]}", call(new GetTemplatesOperator(db), new FakeContext()).response);
	}

	@Test
	void template_is_stored_listed_with_its_schedule_and_published() {
		assertNull(registerTemplate("Cook", OFFICE_WEEK).status);
		assertEquals(EventType.TEMPLATE_REGISTRATION, broker.published.getLast().type());
		String list = call(new GetTemplatesOperator(db), new FakeContext()).response;
		assertTrue(list.contains("\"name\":\"Cook\"") && list.contains("\"start\":\"09:00\"") && list.contains("PT8H"), list);
	}

	@Test
	void template_without_name_schedule_or_work_days_is_a_400() {
		assertEquals(BAD_REQUEST, call(new RegisterTemplateOperator(db, broker), new FakeContext().body("{\"schedule\":%s}".formatted(OFFICE_WEEK))).status, "no name");
		assertEquals(BAD_REQUEST, registerTemplate("", OFFICE_WEEK).status, "empty name");
		assertEquals(BAD_REQUEST, call(new RegisterTemplateOperator(db, broker), new FakeContext().body("{\"name\":\"Cook\"}")).status, "no schedule");
		assertEquals(BAD_REQUEST, registerTemplate("Cook", "{\"workDays\":[]}").status, "no work days");
		assertEquals(BAD_REQUEST, call(new RegisterTemplateOperator(db, broker), new FakeContext().body("not json")).status, "malformed");
		assertEquals(BAD_REQUEST, call(new RegisterTemplateOperator(db, broker), new FakeContext()).status, "no body");
		assertTrue(db.templates().isEmpty());
		assertFalse(broker.types().contains(EventType.TEMPLATE_REGISTRATION));
	}

	@Test
	void duplicate_template_name_is_rejected_ignoring_case() {
		registerTemplate("Cook", OFFICE_WEEK);
		FakeContext dup = registerTemplate("cook", OFFICE_WEEK);
		assertEquals(BAD_REQUEST, dup.status);
		assertTrue(dup.response.contains("already exists"), dup.response);
		assertEquals(1, db.templates().size());
	}

	@Test
	void deleting_a_template_removes_it_and_frees_the_name() {
		registerTemplate("Cook", OFFICE_WEEK);
		assertNull(deleteTemplate("COOK").status, "names match ignoring case");
		assertEquals(EventType.TEMPLATE_REMOVAL, broker.published.getLast().type());
		assertTrue(db.templates().isEmpty());
		assertEquals(NOT_FOUND, deleteTemplate("Cook").status, "already gone");
		assertNull(registerTemplate("Cook", OFFICE_WEEK).status, "name can be reused");
	}

	@Test
	void deleting_a_template_does_not_touch_employees_who_got_its_schedule() {
		registerTemplate("Cook", OFFICE_WEEK);
		String id = assign(OFFICE_WEEK);
		deleteTemplate("Cook");
		assertEquals(1, db.employee(UUID.fromString(id)).orElseThrow().schedule().daysWorked().size());
	}

	// ---------- helpers ----------

	private FakeContext registerTemplate(String name, String scheduleJson) {
		return call(new RegisterTemplateOperator(db, broker), new FakeContext().body("{\"name\":\"%s\",\"schedule\":%s}".formatted(name, scheduleJson)));
	}

	private FakeContext deleteTemplate(String name) {
		return call(new DeleteTemplateOperator(db, broker), new FakeContext().path("template_name", name));
	}

	private String assign(String scheduleJson) {
		String id = UUID.randomUUID().toString();
		call(new AssignEmployeeOperator(db, broker), new FakeContext().path("account_id", id).body(employeeJson("Ana", "cook", scheduleJson)));
		return id;
	}

	private FakeContext assignRaw(String id, String body) {
		return call(new AssignEmployeeOperator(db, broker), new FakeContext().path("account_id", id).body(body));
	}

	private static String employeeJson(String name, String role, String scheduleJson) {
		return """
				{"name":"%s","role":{"name":"%s"},"department":{"name":"Kitchen"},
				 "contract":{"start":"2026-01-01T00:00","end":"2027-01-01T00:00","freeDaysAllowance":22},
				 "schedule":%s}""".formatted(name, role, scheduleJson);
	}

	private FakeContext clock(String id, String type) {
		return call(new RegisterClockInOperator(db, broker, now), new FakeContext().path("employee_id", id).body("{\"type\":\"%s\",\"origin\":\"WEB\"}".formatted(type)));
	}

	private static Clock at(String instant) {
		return Clock.fixed(Instant.parse(instant), ZoneOffset.UTC);
	}

	private FakeContext assistance(String id) {
		return call(new GetEmployeeAssistanceOperator(db), new FakeContext().path("employee_id", id));
	}

	private static <I, O> FakeContext call(EndpointOperator<I, O> operator, FakeContext ctx) {
		EndpointHandler.of(operator).handle(ctx);
		return ctx;
	}
}

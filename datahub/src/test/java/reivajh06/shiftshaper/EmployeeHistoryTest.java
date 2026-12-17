package reivajh06.shiftshaper;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reivajh06.shiftshaper.architecture.domain.model.ClockIn;
import reivajh06.shiftshaper.architecture.domain.model.ClockInType;
import reivajh06.shiftshaper.architecture.domain.model.Contract;
import reivajh06.shiftshaper.architecture.domain.model.Employee;
import reivajh06.shiftshaper.architecture.domain.model.Role;
import reivajh06.shiftshaper.architecture.domain.model.schedule.Schedule;
import reivajh06.shiftshaper.architecture.domain.model.schedule.Shift;
import reivajh06.shiftshaper.architecture.domain.model.schedule.TimeSlot;
import reivajh06.shiftshaper.architecture.domain.model.schedule.WorkDay;
import reivajh06.shiftshaper.infrastructure.JsonHandler;
import reivajh06.shiftshaper.architecture.domain.model.Origin;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.datahub.operators.EmployeeHistoryOperator;
import reivajh06.shiftshaper.infrastructure.datalake.JsonDatalake;
import reivajh06.shiftshaper.infrastructure.http.EndpointHandler;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static reivajh06.shiftshaper.infrastructure.http.HttpStatus.BAD_REQUEST;

/** GET /api/datahub/history/{employeeId}: clock-ins paired IN→OUT, each shift counted on the day of its IN. */
class EmployeeHistoryTest {

	@TempDir Path dir;
	private JsonDatalake datalake;
	private final UUID ana = UUID.randomUUID();
	private final UUID pablo = UUID.randomUUID();

	@BeforeEach
	void setUp() {
		datalake = new JsonDatalake(dir.toString());
	}

	@Test
	void split_shift_adds_both_halves_and_ignores_other_employees() {
		clock(ana, "IN", "2026-12-14T09:00");
		clock(ana, "OUT", "2026-12-14T13:00");
		clock(pablo, "IN", "2026-12-14T10:00");
		clock(ana, "IN", "2026-12-14T14:00");
		clock(ana, "OUT", "2026-12-14T17:30");

		JsonObject history = history(new FakeContext().path("employeeId", ana.toString()));

		assertEquals(ana.toString(), history.get("employeeId").getAsString());
		assertEquals(4, history.getAsJsonArray("records").size());
		assertDay(history.getAsJsonArray("daysWorked"), 0, "2026-12-14", "PT7H30M");
	}

	@Test
	void night_shift_counts_on_the_day_of_its_in_and_brings_its_out() {
		clock(ana, "IN", "2026-12-15T22:00");  // Tuesday's shift
		clock(ana, "OUT", "2026-12-16T06:00");
		clock(ana, "IN", "2026-12-16T22:00");  // Wednesday's shift
		clock(ana, "OUT", "2026-12-17T06:00");

		JsonObject history = history(range("2026-12-16", "2026-12-16"));

		JsonArray records = history.getAsJsonArray("records");
		assertEquals(2, records.size(), "only Wednesday's shift, with its OUT on Thursday");
		assertEquals("2026-12-16T22:00", records.get(0).getAsJsonObject().get("timestamp").getAsString());
		assertEquals("2026-12-17T06:00", records.get(1).getAsJsonObject().get("timestamp").getAsString());
		assertEquals(1, history.getAsJsonArray("daysWorked").size());
		assertDay(history.getAsJsonArray("daysWorked"), 0, "2026-12-16", "PT8H");
	}

	@Test
	void open_shift_is_listed_with_no_hours() {
		clock(ana, "IN", "2026-12-14T09:00");

		JsonObject history = history(new FakeContext().path("employeeId", ana.toString()));

		assertEquals(1, history.getAsJsonArray("records").size());
		assertDay(history.getAsJsonArray("daysWorked"), 0, "2026-12-14", "PT0S");
	}

	@Test
	void filters_are_optional_and_inclusive() {
		clock(ana, "IN", "2026-12-14T09:00");
		clock(ana, "OUT", "2026-12-14T17:00");
		clock(ana, "IN", "2026-12-16T09:00");
		clock(ana, "OUT", "2026-12-16T17:00");

		assertEquals(2, history(new FakeContext().path("employeeId", ana.toString())).getAsJsonArray("daysWorked").size(), "no filters: whole history");
		assertEquals(1, history(range("2026-12-14", "2026-12-14")).getAsJsonArray("daysWorked").size(), "from = to: one day");
		assertEquals(1, history(new FakeContext().path("employeeId", ana.toString()).query("from", "2026-12-15")).getAsJsonArray("daysWorked").size(), "only from");
		assertEquals(1, history(new FakeContext().path("employeeId", ana.toString()).query("to", "2026-12-15")).getAsJsonArray("daysWorked").size(), "only to");
	}

	@Test
	void unknown_employee_has_an_empty_history() {
		clock(ana, "IN", "2026-12-14T09:00");

		JsonObject history = history(new FakeContext().path("employeeId", pablo.toString()));

		assertEquals(0, history.getAsJsonArray("records").size());
		assertEquals(0, history.getAsJsonArray("daysWorked").size());
	}

	@Test
	void malformed_id_or_dates_are_a_400() {
		assertEquals(BAD_REQUEST, call(new FakeContext().path("employeeId", "not-a-uuid")).status, "bad id");
		assertEquals(BAD_REQUEST, call(new FakeContext().path("employeeId", ana.toString()).query("from", "14/12/2026")).status, "bad date");
		assertEquals(BAD_REQUEST, call(range("2026-12-16", "2026-12-14")).status, "from after to");
	}

	@Test
	void incidents_use_the_schedule_in_force_when_the_shift_started() throws Exception {
		register("2026-12-01T00:00", mondayAt("09:00"));
		register("2026-12-15T00:00", mondayAt("10:00"));
		clock(ana, "IN", "2026-12-14T09:30");
		clock(ana, "OUT", "2026-12-14T16:00");
		clock(ana, "IN", "2026-12-21T10:00");
		clock(ana, "OUT", "2026-12-21T18:00");

		JsonArray days = history(new FakeContext().path("employeeId", ana.toString())).getAsJsonArray("daysWorked");

		assertEquals("[\"LATE\",\"EARLY_LEAVE\"]", days.get(0).getAsJsonObject().get("incidents").toString());
		assertEquals("[]", days.get(1).getAsJsonObject().get("incidents").toString(), "on time for the new 10:00 schedule");
	}

	@Test
	void incidents_use_the_tolerance_in_force_when_the_shift_started() throws Exception {
		register("2026-12-01T00:00", mondayAt("09:00"));
		write("tolerance_changed", "2026-12-10T00:00", "\"PT45M\"");
		clock(ana, "IN", "2026-12-14T09:30");
		clock(ana, "OUT", "2026-12-14T17:00");
		clock(ana, "IN", "2026-12-07T09:30");
		clock(ana, "OUT", "2026-12-07T17:00");

		JsonArray days = history(new FakeContext().path("employeeId", ana.toString())).getAsJsonArray("daysWorked");

		assertEquals("[\"LATE\"]", days.get(0).getAsJsonObject().get("incidents").toString(), "07/12: default 10 min tolerance");
		assertEquals("[]", days.get(1).getAsJsonObject().get("incidents").toString(), "14/12: 45 min tolerance");
	}

	@Test
	void without_a_known_schedule_there_is_nothing_to_judge() {
		clock(ana, "IN", "2026-12-14T09:30");
		clock(ana, "OUT", "2026-12-14T16:00");

		assertEquals("[]", history(new FakeContext().path("employeeId", ana.toString())).getAsJsonArray("daysWorked").get(0).getAsJsonObject().get("incidents").toString());
	}

	// ---------- helpers ----------

	private Employee mondayAt(String start) {
		Schedule schedule = new Schedule(List.of(new WorkDay(DayOfWeek.MONDAY, List.of(Shift.continuous(new TimeSlot(LocalTime.parse(start), Duration.ofHours(8)))))));
		Contract contract = new Contract(LocalDateTime.parse("2026-01-01T00:00"), LocalDateTime.parse("2027-01-01T00:00"), 22);
		return new Employee(ana, "Ana", new Role("cook"), contract, schedule, null);
	}

	private void register(String timestamp, Employee employee) throws Exception {
		write("employee_registration", timestamp, JsonHandler.serialize(employee));
	}

	private void write(String folder, String timestamp, String content) throws Exception {
		Path file = dir.resolve(folder).resolve(timestamp.substring(0, 10) + ".jsonl");
		Files.createDirectories(file.getParent());
		Files.writeString(file, "{\"timestamp\":\"%s\",\"id\":\"%s\",\"type\":\"%s\",\"content\":%s}\n".formatted(timestamp, UUID.randomUUID(), folder.toUpperCase(), content), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
	}

	private void clock(UUID employeeId, String type, String timestamp) {
		datalake.publish(Event.of(EventType.CLOCK_IN, new ClockIn(UUID.randomUUID(), employeeId, ClockInType.valueOf(type), timestamp, Origin.WEB)));
	}

	private FakeContext range(String from, String to) {
		return new FakeContext().path("employeeId", ana.toString()).query("from", from).query("to", to);
	}

	private FakeContext call(FakeContext ctx) {
		EndpointHandler.of(new EmployeeHistoryOperator(datalake)).handle(ctx);
		return ctx;
	}

	private JsonObject history(FakeContext ctx) {
		FakeContext result = call(ctx);
		assertNull(result.status == null || result.status.code() == 200 ? null : result.status, result.response);
		return JsonParser.parseString(result.response).getAsJsonObject();
	}

	private static void assertDay(JsonArray days, int index, String day, String hoursWorked) {
		JsonObject entry = days.get(index).getAsJsonObject();
		assertEquals(day, entry.get("day").getAsString());
		assertEquals(hoursWorked, entry.get("hoursWorked").getAsString());
	}
}

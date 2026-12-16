package reivajh06.shiftshaper;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reivajh06.shiftshaper.architecture.domain.model.ClockIn;
import reivajh06.shiftshaper.architecture.domain.model.ClockInType;
import reivajh06.shiftshaper.architecture.domain.model.Origin;
import reivajh06.shiftshaper.architecture.domain.model.schedule.Schedule;
import reivajh06.shiftshaper.architecture.domain.model.schedule.Shift;
import reivajh06.shiftshaper.architecture.domain.model.schedule.TimeSlot;
import reivajh06.shiftshaper.architecture.domain.model.schedule.WorkDay;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.infrastructure.JsonHandler;
import reivajh06.shiftshaper.infrastructure.ShaEncoder;
import reivajh06.shiftshaper.infrastructure.datalake.JsonDatalake;
import reivajh06.shiftshaper.infrastructure.exceptions.EndpointException;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.http.EndpointHandler;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.*;

class InfrastructureTest {

	@Test
	void json_uses_iso_formats_the_frontend_parses() {
		Schedule schedule = new Schedule(List.of(new WorkDay(DayOfWeek.MONDAY,
				List.of(Shift.continuous(new TimeSlot(LocalTime.of(9, 0), Duration.ofHours(8)))))));
		String json = JsonHandler.serialize(schedule);
		assertTrue(json.contains("\"start\":\"09:00\""), json);
		assertTrue(json.contains("\"duration\":\"PT8H\""), json);
		assertEquals(json, JsonHandler.serialize(JsonHandler.deserialize(json, Schedule.class)));
	}

	@Test
	void passwords_hash_to_sha256_hex() {
		assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", ShaEncoder.encode("abc"));
	}

	@Test
	void datalake_stores_events_by_type_and_day_and_reads_them_back(@TempDir Path dir) throws Exception {
		JsonDatalake datalake = new JsonDatalake(dir.toString());
		ClockIn clockIn = new ClockIn(UUID.randomUUID(), UUID.randomUUID(), ClockInType.IN, "2026-12-15T09:00", Origin.WEB);
		datalake.publish(Event.of(EventType.CLOCK_IN, clockIn));
		datalake.publish(Event.of(EventType.CLOCK_IN, clockIn));

		Path file = dir.resolve("clock_in").resolve(LocalDate.now() + ".jsonl");
		assertEquals(2, Files.readAllLines(file).size(), "one JSON line per event, appended");
		List<Event> events = datalake.readEvents(EventType.CLOCK_IN);
		assertEquals(2, events.size());
		assertEquals(clockIn, events.getFirst().contentAs(ClockIn.class));
		assertTrue(datalake.readEvents(EventType.LOGIN).isEmpty());
	}

	@Test
	void handler_sends_operator_output_as_json() {
		FakeContext ctx = handle((c, in) -> Map.of("ok", true), "{}");
		assertEquals(HttpStatus.OK, ctx.status);
		assertEquals("{\"ok\":true}", ctx.response);
	}

	@Test
	void handler_turns_endpoint_exceptions_into_their_status_and_message() {
		FakeContext ctx = handle((c, in) -> { throw new EndpointException(HttpStatus.NOT_FOUND, "nope"); }, null);
		assertEquals(HttpStatus.NOT_FOUND, ctx.status);
		assertTrue(ctx.response.contains("\"message\":\"nope\""), ctx.response);
	}

	@Test
	void handler_hides_unexpected_errors_behind_a_500() {
		FakeContext ctx = handle((c, in) -> { throw new IllegalStateException("secret internals"); }, null);
		assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, ctx.status);
		assertFalse(ctx.response.contains("secret internals"));
	}

	@Test
	void uuid_path_param_rejects_bad_ids_with_400() {
		EndpointException e = assertThrows(EndpointException.class, () -> new FakeContext().path("id", "not-a-uuid").uuidPathParam("id"));
		assertEquals(HttpStatus.BAD_REQUEST, e.errorCode());
	}

	private static FakeContext handle(BiFunction<EndpointContext, String, Object> run, String body) {
		FakeContext ctx = new FakeContext().body(body);
		EndpointHandler.of(new EndpointOperator<String, Object>() {
			@Override public Object run(EndpointContext c, String input) { return run.apply(c, input); }
			@Override public String parseInput(String b) { return b; }
		}).handle(ctx);
		return ctx;
	}
}

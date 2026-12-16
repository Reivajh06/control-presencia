package reivajh06.shiftshaper;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reivajh06.shiftshaper.architecture.domain.model.Role;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.infrastructure.datalake.JsonDatalake;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The datahub's job: subscribe to "#" and persist every event, whatever its type, after the broker's JSON round trip. */
class DatalakeSubscriptionTest {

	@Test
	void every_event_type_reaches_the_datalake(@TempDir Path dir) {
		JsonDatalake datalake = new JsonDatalake(dir.toString());
		InMemoryEventBroker broker = new InMemoryEventBroker();
		broker.subscribe("datalake", "#", datalake::publish); // same wiring as DatahubEntrypoint

		for (EventType type : EventType.values()) broker.publish(Event.of(type, new Role("x")));

		for (EventType type : EventType.values())
			assertEquals(1, datalake.readEvents(type).size(), type + " was not stored");
	}
}

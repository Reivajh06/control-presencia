package reivajh06.shiftshaper.architecture.ports;

import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.events.EventType;

import java.util.List;

public interface Datalake {

	void publish(Event event);

	List<Event> readEvents(EventType eventType);
}

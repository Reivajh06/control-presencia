package reivajh06.shiftshaper.ports;

import java.util.List;

public interface Datalake {

	void publish(Event event);

	List<Event> readEvents(EventType eventType);
}

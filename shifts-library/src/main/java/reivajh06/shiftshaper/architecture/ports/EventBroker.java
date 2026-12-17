package reivajh06.shiftshaper.architecture.ports;

import reivajh06.shiftshaper.architecture.events.Event;

import java.util.function.Consumer;

public interface EventBroker extends AutoCloseable {
	
	void connect();

	void publish(Event event);

	void subscribe(String subscriber, String topic, Consumer<Event> handler);
}

package reivajh06.shiftshaper.ports;

import java.util.function.Consumer;

public interface EventBroker extends AutoCloseable {
	
	void connect();

	void publish(Event event);

	void subscribe(String subscriber, String topic, Consumer<Event> handler);
}

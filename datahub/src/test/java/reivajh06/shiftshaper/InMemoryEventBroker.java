package reivajh06.shiftshaper;

import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.infrastructure.JsonHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class InMemoryEventBroker implements EventBroker {

	private record Subscription(String topicPattern, Consumer<Event> handler) {}

	private final List<Subscription> subscriptions = new ArrayList<>();

	@Override
	public void connect() {

	}

	@Override
	public void publish(Event event) {
		String json = JsonHandler.serialize(event);

		subscriptions.stream()
				.filter(s -> event.type().topic().matches(s.topicPattern()))
				.forEach(s -> s.handler().accept(JsonHandler.deserialize(json, Event.class)));
	}

	@Override
	public void subscribe(String subscriber, String topic, Consumer<Event> handler) {
		String topicPattern = topic
				.replace(".", "\\.")
				.replace("*", "[^.]+")
				.replace("#", ".*");

		subscriptions.add(new Subscription(topicPattern, handler));
	}

	@Override
	public void close() {
	}
}

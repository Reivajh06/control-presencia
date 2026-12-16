package reivajh06.shiftshaper;

import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.infrastructure.JsonHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Synchronous broker: records every event and delivers it (JSON round-tripped, like RabbitMQ) to matching subscribers. */
public class RecordingBroker implements EventBroker {

	private record Subscription(String topicPattern, Consumer<Event> handler) {}

	public final List<Event> published = new ArrayList<>();
	private final List<Subscription> subscriptions = new ArrayList<>();

	public List<EventType> types() {
		return published.stream().map(Event::type).toList();
	}

	@Override public void connect() {}
	@Override public void close() {}

	@Override
	public void publish(Event event) {
		published.add(event);
		String json = JsonHandler.serialize(event);
		subscriptions.stream()
				.filter(s -> event.type().topic().matches(s.topicPattern()))
				.forEach(s -> s.handler().accept(JsonHandler.deserialize(json, Event.class)));
	}

	@Override
	public void subscribe(String subscriber, String topic, Consumer<Event> handler) {
		subscriptions.add(new Subscription(topic.replace(".", "\\.").replace("*", "[^.]+").replace("#", ".*"), handler));
	}
}

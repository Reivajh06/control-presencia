package reivajh06.shiftshaper.architecture.events;

import reivajh06.shiftshaper.infrastructure.JsonHandler;

import java.time.LocalDateTime;
import java.util.UUID;

public class Event {

	public static Event of(EventType type, Object content) {
		return new Event(type, content);
	}

	private final String timestamp;
	private final UUID id;
	private final EventType type;
	private final Object content;

	private Event(EventType type, Object content) {
		timestamp = LocalDateTime.now().toString();
		id = UUID.randomUUID();
		this.type = type;
		this.content = content;
	}

	public String timestamp() {
		return timestamp;
	}

	public UUID id() {
		return id;
	}

	public EventType type() {
		return type;
	}

	public Object content() {
		return content;
	}

	public <C> C contentAs(Class<C> type) {
		return JsonHandler.deserialize(JsonHandler.serialize(content), type);
	}
}

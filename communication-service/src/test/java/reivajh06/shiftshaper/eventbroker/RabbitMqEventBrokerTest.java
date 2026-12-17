package reivajh06.shiftshaper.eventbroker;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.ConnectionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reivajh06.shiftshaper.architecture.domain.model.Role;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.events.EventType;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Integration test: needs RabbitMQ on localhost:5672 (docker compose up -d); skipped otherwise. */
class RabbitMqEventBrokerTest {

	private final String subscriber = "test-" + UUID.randomUUID(); // unique queues, so runs never interfere
	private final List<String> queues = new ArrayList<>();
	private RabbitMqEventBroker broker;

	@BeforeEach
	void connect() {
		assumeTrue(rabbitIsUp(), "RabbitMQ is not running on localhost:5672");
		broker = new RabbitMqEventBroker();
		broker.connect();
	}

	@AfterEach
	void cleanUp() throws Exception {
		if (broker == null) return;
		broker.close();
		ConnectionFactory factory = new ConnectionFactory();
		try (var connection = factory.newConnection(); Channel channel = connection.createChannel()) {
			for (String queue : queues) channel.queueDelete(queue);
		}
	}

	@Test
	void subscribers_only_get_the_topics_they_asked_for() throws Exception {
		BlockingQueue<Event> employees = subscribe("employee.*");
		BlockingQueue<Event> everything = subscribe("#");

		broker.publish(Event.of(EventType.ROLE_REGISTRATION, new Role("cook")));
		broker.publish(Event.of(EventType.EMPLOYEE_REMOVAL, new Role("ignored")));

		assertEquals(EventType.EMPLOYEE_REMOVAL, employees.poll(5, TimeUnit.SECONDS).type());
		assertNull(employees.poll(500, TimeUnit.MILLISECONDS), "role events must not reach employee.* subscribers");
		assertEquals(EventType.ROLE_REGISTRATION, everything.poll(5, TimeUnit.SECONDS).type());
		assertEquals(EventType.EMPLOYEE_REMOVAL, everything.poll(5, TimeUnit.SECONDS).type());
	}

	@Test
	void event_content_survives_the_trip() throws Exception {
		BlockingQueue<Event> received = subscribe("role.*");
		Event sent = Event.of(EventType.ROLE_REGISTRATION, new Role("Cook"));
		broker.publish(sent);
		Event got = received.poll(5, TimeUnit.SECONDS);
		assertEquals(sent.id(), got.id());
		assertEquals(new Role("Cook"), got.contentAs(Role.class));
	}

	@Test
	void a_failing_handler_does_not_stop_later_deliveries() throws Exception {
		BlockingQueue<Event> received = new LinkedBlockingQueue<>();
		String topic = "role.*";
		queues.add(subscriber + "/" + topic);
		broker.subscribe(subscriber, topic, e -> {
			if (e.contentAs(Role.class).name().equals("boom")) throw new IllegalStateException("handler failure");
			received.add(e);
		});
		broker.publish(Event.of(EventType.ROLE_REGISTRATION, new Role("boom")));
		broker.publish(Event.of(EventType.ROLE_REGISTRATION, new Role("fine")));
		assertEquals(new Role("fine"), received.poll(5, TimeUnit.SECONDS).contentAs(Role.class));
	}

	private BlockingQueue<Event> subscribe(String topic) {
		BlockingQueue<Event> received = new LinkedBlockingQueue<>();
		queues.add(subscriber + "/" + topic);
		broker.subscribe(subscriber, topic, received::add);
		return received;
	}

	private static boolean rabbitIsUp() {
		try (Socket socket = new Socket()) {
			socket.connect(new InetSocketAddress("localhost", 5672), 500);
			return true;
		} catch (Exception e) {
			return false;
		}
	}
}

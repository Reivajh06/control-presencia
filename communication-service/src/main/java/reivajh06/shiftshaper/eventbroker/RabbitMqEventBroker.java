package reivajh06.shiftshaper.eventbroker;

import com.rabbitmq.client.BuiltinExchangeType;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.MessageProperties;
import reivajh06.shiftshaper.infrastructure.JsonHandler;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.ports.EventBroker;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

public class RabbitMqEventBroker implements EventBroker {

	public static final String EXCHANGE = "shiftshaper.events";

	private static final int DEFAULT_PORT = 5672;
	private static final String DEFAULT_HOST = "localhost";

	private int port;
	private String host;
	private Connection connection;
	private Channel publishChannel;
	private final List<Channel> subscriptionChannels = new ArrayList<>();

	public RabbitMqEventBroker(int port, String host) {
		this.port = port;
		this.host = host;
	}

	public RabbitMqEventBroker() {
		this(DEFAULT_PORT, DEFAULT_HOST);
	}

	@Override
	public void connect() {
		ConnectionFactory factory = new ConnectionFactory();
		factory.setPort(port);
		factory.setHost(host);

		try {
			connection = factory.newConnection();
			publishChannel = createChannel();

		} catch (IOException e) {
			throw new CommunicationException("Error while establishing a connection to the specified mq %s".formatted(host + ":" + port), e);

		} catch (TimeoutException e) {
			throw new CommunicationException("Connection to %s has reached its time limit".formatted(host + ":" + port), e);
		}
	}

	@Override
	public synchronized void publish(Event event) {
		try {
			publishChannel.basicPublish(
					EXCHANGE,
					event.type().topic(),
					MessageProperties.PERSISTENT_TEXT_PLAIN,
					JsonHandler.serialize(event).getBytes(StandardCharsets.UTF_8)
			);

		} catch (IOException e) {
			throw new CommunicationException("Failed to publish event %s".formatted(event.id()), e);
		}
	}

	@Override
	public void subscribe(String subscriber, String topic, Consumer<Event> handler) {
		String queue = subscriber + "/" + topic;

		try {
			Channel channel = createChannel();
			channel.queueDeclare(queue, true, false, false, null);
			channel.queueBind(queue, EXCHANGE, topic);
			channel.basicConsume(queue, false, (tag, delivery) -> {
				long deliveryTag = delivery.getEnvelope().getDeliveryTag();

				try {
					handler.accept(JsonHandler.deserialize(new String(delivery.getBody(), StandardCharsets.UTF_8), Event.class));
					channel.basicAck(deliveryTag, false);

				} catch (RuntimeException e) {
					channel.basicNack(deliveryTag, false, false);
				}
			}, tag -> {});

			subscriptionChannels.add(channel);

		} catch (IOException e) {
			throw new CommunicationException("Subscription of %s to topic %s has failed".formatted(subscriber, topic), e);
		}
	}

	public RabbitMqEventBroker port(int port) {
		this.port = port;
		return this;
	}

	public RabbitMqEventBroker host(String host) {
		this.host = host;
		return this;
	}

	private Channel createChannel() throws IOException {
		Channel channel = connection.createChannel();
		channel.exchangeDeclare(EXCHANGE, BuiltinExchangeType.TOPIC, true);
		return channel;
	}

	@Override
	public void close() throws Exception {
		for(Channel channel : subscriptionChannels) channel.close();
		publishChannel.close();
		connection.close();
	}
}

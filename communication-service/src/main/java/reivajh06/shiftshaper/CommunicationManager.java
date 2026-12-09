package reivajh06.shiftshaper;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.MessageProperties;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeoutException;

public class CommunicationManager implements AutoCloseable {

	private static final int DEFAULT_PORT = 5657;
	private static final String DEFAULT_HOST = "localhost";

	private int port;
	private String host;
	private Connection connection;
	private Channel datalakeChannel;
	private Channel databaseChannel;

	public CommunicationManager(int port, String host) {
		this.port = port;
		this.host = host;
	}

	public CommunicationManager() {
		this(DEFAULT_PORT, DEFAULT_HOST);
	}

	public void deploy() {
		ConnectionFactory factory = new ConnectionFactory();
		factory.setPort(port);
		factory.setHost(host);

		try {
			connection = factory.newConnection();

		} catch (IOException e) {
			throw new CommunicationException("Error while establishing a connection to the specified mq %s".formatted(host + ":" + port), e);

		} catch (TimeoutException e) {
			throw new CommunicationException("Connection to %s has reached its time limit".formatted(host + ":" + port), e);
		}

		databaseChannel = createChannel();
		datalakeChannel = createChannel();
	}

	public synchronized <E> void publishToDatalake(RequestType type, E event) {
		publishTo("datalake", datalakeChannel, type, event);
	}

	public synchronized <E> void publishToDatabase(RequestType type, E event) {
		publishTo("database", databaseChannel, type, event);
	}

	private <E> void publishTo(String exchange, Channel channel, RequestType type, E event) {
		synchronized(channel) {
			try {
				channel.basicPublish(
						exchange,
						type.routingKey,
						MessageProperties.PERSISTENT_TEXT_PLAIN,
						JsonHandler.serialize(event).getBytes(StandardCharsets.UTF_8)
				);

			} catch (IOException e) {
				throw new CommunicationException(
						"Failed to publish request of type %s of exchange %s with event %s".formatted(
								type,
								exchange,
								event
						),
						e
				);
			}
		}
	}

	public CommunicationManager port(int port) {
		this.port = port;
		return this;
	}

	public CommunicationManager host(String host) {
		this.host = host;
		return this;
	}

	private Channel createChannel() {
		try {
			Channel channel = connection.createChannel();
			channel.exchangeDeclare("database", "direct", true);
			channel.queueDeclare("database.requests", true, false, false, null);
			channel.queueBind("database.requests", "database", "employee.register");

			return channel;

		} catch (IOException e) {
			throw new CommunicationException("Channel creation has failed", e);
		}
	}


	@Override
	public void close() throws Exception {
		connection.close();
		datalakeChannel.close();
		databaseChannel.close();
	}
}

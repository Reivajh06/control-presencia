package reivajh06.shiftshaper.eventbroker;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class RabbitMqEventBrokerPortTest {

	@Test
	void connects_to_the_given_port() throws IOException {
		int closedPort;
		try (ServerSocket socket = new ServerSocket(0)) {
			closedPort = socket.getLocalPort();
		}

		CommunicationException e = assertThrows(CommunicationException.class, () -> new RabbitMqEventBroker(closedPort).connect());
		assertTrue(e.getMessage().contains("localhost:" + closedPort), e.getMessage());
	}

	@Test
	void without_a_port_it_connects_to_localhost_5672() throws Exception {
		assumeTrue(rabbitIsUp(), "RabbitMQ is not running on localhost:5672");

		RabbitMqEventBroker broker = new RabbitMqEventBroker();
		assertDoesNotThrow(broker::connect);
		broker.close();
	}

	private static boolean rabbitIsUp() {
		try (Socket socket = new Socket()) {
			socket.connect(new InetSocketAddress("localhost", 5672), 500);
			return true;
		} catch (IOException e) {
			return false;
		}
	}
}

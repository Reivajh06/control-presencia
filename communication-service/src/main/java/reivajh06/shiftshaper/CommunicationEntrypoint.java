package reivajh06.shiftshaper;

import reivajh06.shiftshaper.eventbroker.RabbitMqEventBroker;

public class CommunicationEntrypoint {

	public static void main(String[] args) throws Exception {
		RabbitMqEventBroker rabbitMqEventBroker = new RabbitMqEventBroker();
		rabbitMqEventBroker.connect();
	}
}

package reivajh06.shiftshaper;

import reivajh06.shiftshaper.eventbroker.RabbitMqEventBroker;

public class Main {

	public static void main(String[] args) throws Exception {
		RabbitMqEventBroker rabbitMqEventBroker = new RabbitMqEventBroker();
		rabbitMqEventBroker.deploy();
		rabbitMqEventBroker.close();
	}
}

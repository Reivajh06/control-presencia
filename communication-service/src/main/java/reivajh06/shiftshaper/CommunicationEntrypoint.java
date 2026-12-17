package reivajh06.shiftshaper;

import reivajh06.shiftshaper.architecture.domain.services.ArgumentsHandler;
import reivajh06.shiftshaper.eventbroker.RabbitMqEventBroker;

public class CommunicationEntrypoint {

	public static void main(String[] args) throws Exception {
		ArgumentsHandler arguments = new ArgumentsHandler(args);

		RabbitMqEventBroker rabbitMqEventBroker = arguments.argsPresentAt(0) ?
				new RabbitMqEventBroker(arguments.argToInt(0))
				: new RabbitMqEventBroker();
		rabbitMqEventBroker.connect();
	}
}

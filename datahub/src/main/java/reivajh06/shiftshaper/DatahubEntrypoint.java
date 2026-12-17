package reivajh06.shiftshaper;

import reivajh06.shiftshaper.architecture.domain.services.ArgumentsHandler;
import reivajh06.shiftshaper.architecture.ports.Datalake;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.datahub.DatahubApi;
import reivajh06.shiftshaper.eventbroker.RabbitMqEventBroker;
import reivajh06.shiftshaper.infrastructure.datalake.JsonDatalake;

public class DatahubEntrypoint {

	private static final String DEFAULT_DATALAKE_PATH = "temp/datalake";

	public static void main(String[] args) throws Exception {
		ArgumentsHandler arguments = new ArgumentsHandler(args);
		int port = arguments.argsPresentAt(0) ? arguments.argToInt(0) : DatahubApi.DEFAULT_PORT;

		Datalake datalake = new JsonDatalake(arguments.argsPresentAt(1) ? arguments.arg(1) : DEFAULT_DATALAKE_PATH);
		EventBroker eventBroker = arguments.argsPresentAt(2) ?
				new RabbitMqEventBroker(arguments.argToInt(2))
				: new RabbitMqEventBroker();
		eventBroker.connect();

		eventBroker.subscribe("datalake", "#", datalake::publish);

		DatahubApi api = new DatahubApi(port, datalake);
		try {
			api.start();

		} catch(RuntimeException e) {
			eventBroker.close();
			throw e;
		}
	}
}

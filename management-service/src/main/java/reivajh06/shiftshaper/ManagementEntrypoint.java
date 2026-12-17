package reivajh06.shiftshaper;

import reivajh06.shiftshaper.architecture.domain.services.ArgumentsHandler;
import reivajh06.shiftshaper.manager.database.SqliteManagementDatabase;
import reivajh06.shiftshaper.eventbroker.RabbitMqEventBroker;
import reivajh06.shiftshaper.manager.AssistanceTolerance;
import reivajh06.shiftshaper.manager.ManagementApi;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;

public class ManagementEntrypoint {

	public static void main(String[] args) throws Exception {
		ArgumentsHandler arguments = new ArgumentsHandler(args);
		int port = arguments.argsPresentAt(0) ? arguments.argToInt(0) : ManagementApi.DEFAULT_PORT;

		ManagementDatabase database = arguments.argsPresentAt(1) ?
				SqliteManagementDatabase.connect(arguments.arg(1))
				: SqliteManagementDatabase.connect();
		database.init();

		EventBroker eventBroker = arguments.argsPresentAt(2) ?
				new RabbitMqEventBroker(arguments.argToInt(2))
				: new RabbitMqEventBroker();
		eventBroker.connect();

		AssistanceTolerance assistanceTolerance = new AssistanceTolerance();

		ManagementApi api = new ManagementApi(port, database, eventBroker, assistanceTolerance);
		try {
			api.start();

		} catch(RuntimeException e) {
			eventBroker.close();
			throw e;
		}
	}
}

package reivajh06.shiftshaper;

import reivajh06.shiftshaper.manager.database.SqliteManagementDatabase;
import reivajh06.shiftshaper.eventbroker.RabbitMqEventBroker;
import reivajh06.shiftshaper.manager.AssistanceTolerance;
import reivajh06.shiftshaper.manager.ManagementApi;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;

public class ManagementEntrypoint {

	public static void main(String[] args) {
		ManagementDatabase database = SqliteManagementDatabase.connect();
		database.init();

		EventBroker eventBroker = new RabbitMqEventBroker();
		eventBroker.connect();

		AssistanceTolerance assistanceTolerance = new AssistanceTolerance();

		ManagementApi api = new ManagementApi(database, eventBroker, assistanceTolerance);
		api.start();
	}
}
